package com.sandy.aster.gateway.service.audit;

import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.gateway.dao.audit.AuditEntry;
import com.sandy.aster.gateway.dao.audit.repo.AuditEntryRepo;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Records who did what. Never pass it a password or a token. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    public static final String OK = "OK" ;
    public static final String REFUSED = "REFUSED" ;
    public static final String FAILED = "FAILED" ;

    private static final int MAX_DETAIL = 512 ;
    private static final int MAX_PAGE = 200 ;

    private final AuditEntryRepo repo ;
    private final CurrentUser currentUser ;

    /** Something that the current user did. */
    public void record( String action, String target, String detail ) {
        AsterUser user = currentUser.get().orElse( null ) ;
        record( user == null ? null : user.id(), user == null ? null : user.loginName(),
                action, target, OK, detail ) ;
    }

    /** Something that happened without a user. */
    public void recordEvent( String action, String target, String result, String detail ) {
        record( null, null, action, target, result, detail ) ;
    }

    public void record( Long userId, String loginName, String action, String target,
                        String result, String detail ) {
        AuditEntry entry = new AuditEntry() ;
        entry.setAt( Instant.now() ) ;
        entry.setUserId( userId ) ;
        entry.setLoginName( loginName ) ;
        entry.setAction( action ) ;
        entry.setTarget( target ) ;
        entry.setResult( result ) ;
        entry.setDetail( detail == null || detail.length() <= MAX_DETAIL
                         ? detail : detail.substring( 0, MAX_DETAIL ) ) ;
        repo.save( entry ) ;
        log.info( "{} {} by {}: {}", action, target, loginName, result ) ;
    }

    // ---------------- Searching ----------------------------------------------

    /**
     * All parts are optional.
     *
     * @param user   Login name
     * @param target Part of the name of what was changed
     */
    public record AuditFilter( String user, String action, String target, String result, Instant from, Instant to ) {}

    public Page<AuditEntry> search( AuditFilter f, int page, int size ) {
        Specification<AuditEntry> matching = ( entry, query, cb ) -> {
            List<Predicate> all = new ArrayList<>() ;
            if( isSet( f.user() ) )   all.add( cb.equal( entry.get( "loginName" ), f.user() ) ) ;
            if( isSet( f.action() ) ) all.add( cb.equal( entry.get( "action" ), f.action() ) ) ;
            if( isSet( f.result() ) ) all.add( cb.equal( entry.get( "result" ), f.result() ) ) ;
            // Not LIKE, in which '_' and '%' would match anything
            if( isSet( f.target() ) ) all.add( cb.gt( cb.locate( entry.get( "target" ), f.target() ), 0 ) ) ;
            if( f.from() != null )    all.add( cb.greaterThanOrEqualTo( entry.get( "at" ), f.from() ) ) ;
            if( f.to() != null )      all.add( cb.lessThan( entry.get( "at" ), f.to() ) ) ;
            return cb.and( all.toArray( Predicate[]::new ) ) ;
        } ;
        return repo.findAll( matching, PageRequest.of( Math.max( page, 0 ), Math.clamp( size, 1, MAX_PAGE ),
                                                       Sort.Direction.DESC, "id" ) ) ;
    }

    /** Those that occur. */
    public List<String> getActions() {
        return repo.findActions() ;
    }

    private boolean isSet( String s ) {
        return s != null && !s.isBlank() ;
    }
}
