package com.sandy.aster.gateway.service.session;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Optional;

/** Knows who makes a request. */
public interface SessionUsers {

    String COOKIE = "ASTER_SESSION" ;

    /** Empty for a guest. */
    Optional<GatewayUser> get( HttpServletRequest request ) ;

    void logout( HttpServletResponse response ) ;
}
