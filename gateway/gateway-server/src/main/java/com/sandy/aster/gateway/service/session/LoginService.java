package com.sandy.aster.gateway.service.session;

import com.sandy.aster.core.api.AsterException;
import com.sandy.aster.gateway.dao.user.User;
import com.sandy.aster.gateway.dao.user.repo.UserRepo;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.user.Passwords;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class LoginService {

    private static final int MAX_NAME = 64 ;

    private static class LoginFailedException extends AsterException {
        LoginFailedException() {
            // Doesn't say which: that would tell which login names exist
            super( HttpStatus.UNAUTHORIZED, "Wrong login name or password", null ) ;
        }
    }

    private final UserRepo users ;
    private final Passwords passwords ;
    private final LoginThrottle throttle ;
    private final SessionService sessions ;
    private final AuditService audit ;
    private final TransactionTemplate tx ;

    /** @return The new session's token */
    public String login( String loginName, String password, String device, String address ) {
        String name = loginName.length() <= MAX_NAME ? loginName : loginName.substring( 0, MAX_NAME ) ;
        throttle.attempt( name, address ) ;

        User user = users.findByLoginName( name ).orElse( null ) ;
        boolean ok = passwords.matches( password, user == null ? null : user.getPasswordHash() ) ;
        if( !ok || !user.isEnabled() ) {
            // Not the name of an unknown user: people type passwords there by mistake
            audit.record( user == null ? null : user.getId(), user == null ? null : user.getLoginName(),
                          "LOGIN", null, AuditService.REFUSED, address ) ;
            throw new LoginFailedException() ;
        }

        throttle.succeeded( name, address ) ;
        return tx.execute( s -> {
            // The user may have been disabled or given a new password meanwhile
            User fresh = users.findById( user.getId() )
                    .filter( u -> u.isEnabled() && u.getPasswordHash().equals( user.getPasswordHash() ) )
                    .orElseThrow( LoginFailedException::new ) ;
            fresh.setLastLoginAt( Instant.now() ) ;
            audit.record( fresh.getId(), fresh.getLoginName(), "LOGIN", null, AuditService.OK, address ) ;
            return sessions.begin( fresh.getId(), device, address ) ;
        } ) ;
    }
}
