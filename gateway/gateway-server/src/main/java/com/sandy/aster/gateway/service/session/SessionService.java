package com.sandy.aster.gateway.service.session;

import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.gateway.dao.audit.repo.AuditEntryRepo;
import com.sandy.aster.gateway.dao.session.UserSession;
import com.sandy.aster.gateway.dao.session.repo.UserSessionRepo;
import com.sandy.aster.gateway.dao.user.GatewayRole;
import com.sandy.aster.gateway.dao.user.User;
import com.sandy.aster.gateway.dao.user.UserRole;
import com.sandy.aster.gateway.dao.user.repo.UserRepo;
import com.sandy.aster.gateway.dao.user.repo.UserRoleRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Sessions of logged-in users. The browser holds a random token, and the
 * database only its hash.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

    public static final Duration MAX_IDLE = Duration.ofDays( 30 ) ;
    public static final Duration MAX_AGE = Duration.ofDays( 180 ) ;

    private static final Duration TOUCH_AFTER = Duration.ofMinutes( 5 ) ;
    private static final Duration HISTORY = Duration.ofDays( 365 ) ;
    private static final int MAX_CACHED = 1000 ;

    /** @param sessionId The session's ID, which isn't secret */
    public record Active( long sessionId, GatewayUser user, Instant createdAt, Instant lastUsedAt ) {}

    private final UserSessionRepo sessions ;
    private final UserRepo users ;
    private final UserRoleRepo roles ;
    private final AuditEntryRepo auditEntries ;
    private final TransactionTemplate tx ;

    private final SecureRandom random = new SecureRandom() ;

    // Both guarded by the cache itself
    private final Map<String, Active> cache = new HashMap<>() ;
    private long changes = 0 ;

    // ---------------- Finding ------------------------------------------------

    public Optional<Active> find( String token ) {
        String hash = hash( token ) ;
        Active active ;
        long before ;
        synchronized( cache ) {
            active = cache.get( hash ) ;
            before = changes ;
        }
        if( active == null ) {
            active = read( hash ) ;
            if( active == null ) return Optional.empty() ;
            remember( hash, active, before ) ;
        }

        Instant now = Instant.now() ;
        if( isExpired( active, now ) ) return Optional.empty() ;
        if( active.lastUsedAt().plus( TOUCH_AFTER ).isBefore( now ) ) touch( hash, active, now, before ) ;
        return Optional.of( active ) ;
    }

    private Active read( String hash ) {
        UserSession session = sessions.findByTokenHash( hash ).orElse( null ) ;
        if( session == null ) return null ;
        User user = users.findById( session.getUserId() ).filter( User::isEnabled ).orElse( null ) ;
        if( user == null ) return null ;

        Map<String, Set<String>> granted = new HashMap<>() ;
        for( UserRole r : roles.findByUserId( user.getId() ) ) {
            granted.computeIfAbsent( r.getAppId(), a -> new HashSet<>() ).add( r.getRole() ) ;
        }
        return new Active( session.getId(),
                           new GatewayUser( user.getId(), user.getLoginName(), user.getDisplayName(),
                                            user.getGatewayRole() == GatewayRole.ADMIN,
                                            user.isMustChangePassword(), granted ),
                           session.getCreatedAt(), session.getLastUsedAt() ) ;
    }

    // Not if anything was changed since it was read: it could be out of date
    private void remember( String hash, Active active, long before ) {
        synchronized( cache ) {
            if( changes != before ) return ;
            if( cache.size() >= MAX_CACHED ) cache.clear() ;
            cache.put( hash, active ) ;
        }
    }

    private void touch( String hash, Active active, Instant now, long before ) {
        tx.executeWithoutResult( s -> sessions.touch( active.sessionId(), now ) ) ;
        remember( hash, new Active( active.sessionId(), active.user(), active.createdAt(), now ), before ) ;
    }

    private boolean isExpired( Active a, Instant now ) {
        return a.lastUsedAt().plus( MAX_IDLE ).isBefore( now ) || a.createdAt().plus( MAX_AGE ).isBefore( now ) ;
    }

    /** To be called after every change to a user, role or session. */
    public void forgetCached() {
        synchronized( cache ) {
            changes++ ;
            cache.clear() ;
        }
    }

    public List<UserSession> getSessions( long userId ) {
        Instant now = Instant.now() ;
        return sessions.findByUserIdOrderByLastUsedAtDesc( userId ).stream()
                .filter( s -> s.getLastUsedAt().plus( MAX_IDLE ).isAfter( now ) &&
                              s.getCreatedAt().plus( MAX_AGE ).isAfter( now ) )
                .toList() ;
    }

    // ---------------- Beginning and ending -----------------------------------

    /** @return The token, which is stored nowhere */
    @Transactional
    public String begin( long userId, String device, String address ) {
        byte[] bytes = new byte[ 32 ] ;
        random.nextBytes( bytes ) ;
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString( bytes ) ;

        Instant now = Instant.now() ;
        UserSession session = new UserSession() ;
        session.setTokenHash( hash( token ) ) ;
        session.setUserId( userId ) ;
        session.setDevice( device ) ;
        session.setAddress( address ) ;
        session.setCreatedAt( now ) ;
        session.setLastUsedAt( now ) ;
        sessions.save( session ) ;
        return token ;
    }

    /** @throws NotFoundException also if it is another user's */
    public void end( long userId, long sessionId ) {
        change( () -> {
            UserSession session = sessions.findById( sessionId )
                    .filter( s -> s.getUserId() == userId )
                    .orElseThrow( () -> new NotFoundException( "Session not found" ) ) ;
            sessions.delete( session ) ;
        } ) ;
    }

    public void endAll( long userId ) {
        change( () -> deleteAll( userId, null ) ) ;
    }

    /**
     * Within the caller's transaction. The caller forgets the cache afterwards.
     *
     * @param except A session to keep, or null
     */
    public void deleteAll( long userId, Long except ) {
        sessions.deleteAll( sessions.findByUserIdOrderByLastUsedAtDesc( userId ).stream()
                .filter( s -> !s.getId().equals( except ) ).toList() ) ;
    }

    private void change( Runnable action ) {
        try {
            tx.executeWithoutResult( s -> action.run() ) ;
        }
        finally {
            forgetCached() ;
        }
    }

    // ---------------- Housekeeping -------------------------------------------

    /** Expired sessions are refused anyway. This keeps the tables small. */
    @Scheduled( fixedDelay = 6 * 3600_000, initialDelay = 60_000 )
    public void cleanUp() {
        Instant now = Instant.now() ;
        List<Long> expired = sessions.findExpired( now.minus( MAX_IDLE ), now.minus( MAX_AGE ) ) ;
        if( !expired.isEmpty() ) sessions.deleteAllByIdInBatch( expired ) ;
        List<Long> old = auditEntries.findOld( now.minus( HISTORY ) ) ;
        if( !old.isEmpty() ) auditEntries.deleteAllByIdInBatch( old ) ;
        log.debug( "Deleted {} sessions and {} history entries", expired.size(), old.size() ) ;
    }

    private static String hash( String token ) {
        try {
            byte[] digest = MessageDigest.getInstance( "SHA-256" )
                                         .digest( token.getBytes( StandardCharsets.UTF_8 ) ) ;
            return HexFormat.of().formatHex( digest ) ;
        }
        catch( NoSuchAlgorithmException e ) {
            throw new IllegalStateException( e ) ;
        }
    }
}
