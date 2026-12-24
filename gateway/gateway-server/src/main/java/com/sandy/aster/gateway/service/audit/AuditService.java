package com.sandy.aster.gateway.service.audit;

import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.gateway.dao.audit.AuditEntry;
import com.sandy.aster.gateway.dao.audit.repo.AuditEntryRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;

/** Records who did what. Never pass it a password or a token. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    public static final String OK = "OK" ;
    public static final String REFUSED = "REFUSED" ;

    private static final int MAX_DETAIL = 512 ;

    private final AuditEntryRepo repo ;
    private final CurrentUser currentUser ;

    /** Something that the current user did. */
    public void record( String action, String target, String detail ) {
        AsterUser user = currentUser.get().orElse( null ) ;
        record( user == null ? null : user.id(), user == null ? null : user.loginName(),
                action, target, OK, detail ) ;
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
}
