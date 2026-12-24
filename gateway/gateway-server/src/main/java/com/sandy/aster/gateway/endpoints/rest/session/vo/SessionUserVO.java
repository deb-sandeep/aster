package com.sandy.aster.gateway.endpoints.rest.session.vo;

import com.sandy.aster.gateway.service.session.GatewayUser;

import java.util.Set;

/** @param roles In the application that asks */
public record SessionUserVO( long id, String loginName, String displayName, Set<String> roles,
                             boolean mustChangePassword ) {

    public SessionUserVO( GatewayUser user, Set<String> roles ) {
        this( user.id(), user.loginName(), user.displayName(), roles, user.mustChangePassword() ) ;
    }
}
