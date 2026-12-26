package com.sandy.aster.gateway.service.alert;

import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.gateway.dao.alert.Alert;
import com.sandy.aster.gateway.dao.alert.AlertView;
import com.sandy.aster.gateway.dao.alert.Severity;
import com.sandy.aster.gateway.dao.alert.repo.AlertRepo;
import com.sandy.aster.gateway.dao.alert.repo.AlertUserRepo;
import com.sandy.aster.gateway.service.session.GatewayUser;
import com.sandy.aster.gateway.service.session.UserRoles;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Keeps the alerts, and what each user has done with them. */
@Service
@RequiredArgsConstructor
public class AlertService {

    private static final Duration KEEP = Duration.ofDays( 90 ) ;
    private static final int MAX_PAGE = 200 ;

    /** @param platform Whether the gateway noticed it, instead of the application */
    public record Source( String appId, boolean platform, String key ) {}

    /**
     * @param detail Can be null
     * @param link   An address on this server. Can be null
     * @param role   In the application. Null for admins only
     */
    public record Report( Severity severity, String title, String detail, String link, String role ) {}

    /** All parts are optional. The last three only narrow the search if they are true. */
    public record AlertFilter( String app, Severity severity, Boolean open, Boolean unread, Boolean pinned ) {}

    /** @param urgent Whether one of them is an error or worse, and lasts */
    public record Count( int unread, boolean urgent ) {}

    private final AlertRepo repo ;
    private final AlertUserRepo userRepo ;
    private final UserRoles userRoles ;

    // ---------------- Reporting ----------------------------------------------

    /**
     * Begins an alert, or counts one more occurrence of the one that lasts.
     *
     * @param at The same occurrence, or an earlier one, isn't counted again
     */
    @Transactional
    public void raise( Source source, Report report, Instant at ) {
        Instant time = at.truncatedTo( ChronoUnit.MILLIS ) ;
        Alert alert = findOpen( source ).orElse( null ) ;
        if( alert == null ) {
            alert = new Alert() ;
            alert.setAppId( source.appId() ) ;
            alert.setPlatform( source.platform() ) ;
            alert.setAlertKey( source.key() ) ;
            alert.setRaisedAt( time ) ;
        }
        else {
            if( !time.isAfter( alert.getLastAt() ) ) return ;
            if( report.severity().compareTo( alert.getSeverity() ) > 0 ) {
                // Worse than what was read and mailed
                alert.setMailedAt( null ) ;
                userRepo.findByAlertId( alert.getId() ).forEach( u -> u.setReadAt( null ) ) ;
            }
        }
        alert.setSeverity( report.severity() ) ;
        alert.setTitle( report.title() ) ;
        alert.setDetail( report.detail() ) ;
        alert.setLink( report.link() ) ;
        alert.setRole( report.role() ) ;
        alert.setLastAt( time ) ;
        alert.setOccurrences( alert.getOccurrences() + 1 ) ;
        repo.save( alert ) ;
    }

    /** Does nothing if there is no such alert. */
    @Transactional
    public void resolve( Source source, Instant at ) {
        findOpen( source ).ifPresent( a -> a.setResolvedAt( at.truncatedTo( ChronoUnit.MILLIS ) ) ) ;
    }

    public Optional<Alert> findOpen( Source s ) {
        return repo.findFirstByAppIdAndPlatformAndAlertKeyAndResolvedAtIsNullOrderByIdDesc( s.appId(), s.platform(), s.key() ) ;
    }

    /** What the gateway noticed and still lasts. */
    public List<Source> getOpenOfPlatform() {
        return repo.findByPlatformTrueAndResolvedAtIsNull().stream()
                .map( a -> new Source( a.getAppId(), true, a.getAlertKey() ) ).toList() ;
    }

    // ---------------- Showing ------------------------------------------------

    /** Pinned ones first, then the latest. */
    public Page<AlertView> search( GatewayUser user, AlertFilter f, int page, int size ) {
        String app = f.app() == null || f.app().isBlank() ? null : f.app() ;
        return repo.search( user.id(), user.isAdmin(), rolesOf( user ), app, f.severity(),
                            isTrue( f.open() ), isTrue( f.unread() ), isTrue( f.pinned() ),
                            PageRequest.of( Math.max( page, 0 ), Math.clamp( size, 1, MAX_PAGE ) ) ) ;
    }

    private boolean isTrue( Boolean b ) {
        return b != null && b ;
    }

    /** The applications that have alerts. */
    public List<String> getApps( GatewayUser user ) {
        return repo.findApps( user.id(), user.isAdmin(), rolesOf( user ) ) ;
    }

    public Count count( GatewayUser user ) {
        List<Alert> unread = findUnread( user ) ;
        return new Count( unread.size(), unread.stream().anyMatch(
                a -> a.getResolvedAt() == null && a.getSeverity().isUrgent() ) ) ;
    }

    private List<Alert> findUnread( GatewayUser user ) {
        return repo.findUnread( user.id(), user.isAdmin(), rolesOf( user ) ) ;
    }

    private Set<String> rolesOf( GatewayUser user ) {
        Set<String> all = new HashSet<>() ;
        for( String app : user.roles().keySet() ) {
            userRoles.rolesIn( app, user ).forEach( role -> all.add( app + "/" + role ) ) ;
        }
        // Not every database accepts an empty list
        if( all.isEmpty() ) all.add( "" ) ;
        return all ;
    }

    // ---------------- What a user does ---------------------------------------

    @Transactional
    public void setRead( GatewayUser user, long id, boolean read ) {
        check( user, id ) ;
        userRepo.setRead( id, user.id(), read ? Instant.now() : null ) ;
    }

    /** @param upTo The newest one that the user could see */
    @Transactional
    public void setAllRead( GatewayUser user, long upTo ) {
        Instant now = Instant.now() ;
        for( Alert a : findUnread( user ) ) {
            if( a.getId() <= upTo ) userRepo.setRead( a.getId(), user.id(), now ) ;
        }
    }

    @Transactional
    public void setPinned( GatewayUser user, long id, boolean pinned ) {
        check( user, id ) ;
        userRepo.setPinned( id, user.id(), pinned ) ;
    }

    // The same answer for one that doesn't exist and one that isn't theirs
    private void check( GatewayUser user, long id ) {
        repo.findById( id )
            .filter( a -> user.isAdmin() || rolesOf( user ).contains( a.getAppId() + "/" + a.getRole() ) )
            .orElseThrow( () -> new NotFoundException( "There is no such alert" ) ) ;
    }

    // ---------------- Cleaning up --------------------------------------------

    /** Pinned ones stay. */
    @Scheduled( fixedDelay = 6 * 3600_000, initialDelay = 180_000 )
    public void deleteOld() {
        List<Long> ids = repo.findOld( Instant.now().minus( KEEP ) ) ;
        if( !ids.isEmpty() ) repo.deleteAllByIdInBatch( ids ) ;
    }
}
