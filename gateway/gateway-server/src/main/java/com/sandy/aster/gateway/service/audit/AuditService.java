package com.sandy.aster.gateway.service.audit;

import com.sandy.aster.core.db.ListConditions;
import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.gateway.dao.audit.AuditEntry;
import com.sandy.aster.gateway.dao.audit.repo.AuditEntryRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.Instant;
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
     * @param user   Part of the login name
     * @param target Part of the name of what was changed
     * @param detail Part of the details
     */
    public record AuditFilter( String user, List<String> action, String target, List<String> result, String detail,
                               Instant from, Instant to ) {}

    /** What the history can be sorted by. */
    public enum AuditSort { TIME, USER, ACTION, TARGET, RESULT, DETAIL }

    /** @param sort The newest first if it is null */
    public Page<AuditEntry> search( AuditFilter f, AuditSort sort, boolean descending, int page, int size ) {
        Specification<AuditEntry> matching = ( entry, query, cb ) -> {
            ListConditions conditions = new ListConditions( cb )
                    .contains( entry.get( "loginName" ), f.user() )
                    .oneOf( entry.get( "action" ), f.action() )
                    .contains( entry.get( "target" ), f.target() )
                    .oneOf( entry.get( "result" ), f.result() )
                    .contains( entry.get( "detail" ), f.detail() )
                    .atLeast( entry.<Instant>get( "at" ), f.from() )
                    .before( entry.<Instant>get( "at" ), f.to() ) ;
            conditions.sort( query, sort == null ? null : switch( sort ) {
                case TIME   -> entry.get( "at" ) ;
                case USER   -> entry.get( "loginName" ) ;
                case ACTION -> entry.get( "action" ) ;
                case TARGET -> entry.get( "target" ) ;
                case RESULT -> entry.get( "result" ) ;
                case DETAIL -> entry.get( "detail" ) ;
            }, descending, entry.get( "id" ) ) ;
            return conditions.toPredicate() ;
        } ;
        return repo.findAll( matching, PageRequest.of( Math.max( page, 0 ), Math.clamp( size, 1, MAX_PAGE ) ) ) ;
    }

    /** Those that occur. */
    public List<String> getActions() {
        return repo.findActions() ;
    }
}
