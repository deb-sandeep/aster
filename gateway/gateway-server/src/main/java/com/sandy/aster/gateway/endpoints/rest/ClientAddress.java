package com.sandy.aster.gateway.endpoints.rest;

import jakarta.servlet.http.HttpServletRequest;

/** Where a request comes from. */
public final class ClientAddress {

    private ClientAddress() {}

    // Caddy sets the header itself, and only programs on this machine can come without it
    public static String of( HttpServletRequest request ) {
        String forwarded = request.getHeader( "X-Forwarded-For" ) ;
        return forwarded == null ? request.getRemoteAddr()
                                 : forwarded.substring( forwarded.lastIndexOf( ',' ) + 1 ).strip() ;
    }
}
