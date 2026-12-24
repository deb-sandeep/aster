package com.sandy.aster.gateway.service.session;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Optional;

/** Knows who makes a request. */
public interface SessionUsers {

    /** The cookie's name ends with it: there is a prefix when it is limited to HTTPS. */
    String COOKIE = "ASTER_SESSION" ;

    /** Empty for a guest. Includes a user who has to change the password first. */
    Optional<GatewayUser> find( HttpServletRequest request ) ;

    /** Empty for a guest, and for a user who has to change the password first. */
    default Optional<GatewayUser> get( HttpServletRequest request ) {
        return find( request ).filter( u -> !u.mustChangePassword() ) ;
    }

    void logout( HttpServletRequest request, HttpServletResponse response ) ;
}
