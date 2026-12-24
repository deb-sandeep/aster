package com.sandy.aster.core.security;

import com.sandy.aster.core.api.NotAllowedException;
import com.sandy.aster.core.api.NotLoggedInException;

import java.util.Optional;

/**
 * The user making the current request. The gateway enforces the access rules
 * in app.json; these methods are for checks that depend on data. There is no
 * user outside a request, such as in a job.
 */
public interface CurrentUser {

    Optional<AsterUser> get() ;

    default boolean isLoggedIn() {
        return get().isPresent() ;
    }

    default boolean hasRole( String role ) {
        return get().map( u -> u.roles().contains( role ) ).orElse( false ) ;
    }

    default AsterUser requireLogin() {
        return get().orElseThrow( NotLoggedInException::new ) ;
    }

    default AsterUser requireRole( String role ) {
        AsterUser user = requireLogin() ;
        if( !user.roles().contains( role ) ) {
            throw new NotAllowedException() ;
        }
        return user ;
    }
}
