package com.sandy.aster.gateway.endpoints.rest.session.vo;

import com.sandy.aster.gateway.service.session.GatewayUser;
import com.sandy.aster.gateway.service.session.UserRoles;

import java.util.Set;

/** @param roles In the application that asks */
public record SessionUserVO( long id, String loginName, String displayName, Set<String> roles,
                             boolean mustChangePassword ) {

    /** Until the password is changed, the user is known but has no roles. */
    public static SessionUserVO of( GatewayUser user, String appId, UserRoles userRoles ) {
        Set<String> roles = user.mustChangePassword() ? Set.of() : userRoles.rolesIn( appId, user ) ;
        return new SessionUserVO( user.id(), user.loginName(), user.displayName(), roles, user.mustChangePassword() ) ;
    }
}
