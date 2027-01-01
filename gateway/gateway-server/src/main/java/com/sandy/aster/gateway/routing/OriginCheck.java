package com.sandy.aster.gateway.routing;

import com.sandy.aster.gateway.service.session.SessionUsers;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Set;

/**
 * Keeps other web sites from acting for a logged-in user. Browsers say in the
 * Origin header which page makes a request, and a page can't change that.
 */
final class OriginCheck {

    private static final Set<String> READS = Set.of( "GET", "HEAD", "OPTIONS" ) ;
    private static final String LOGIN = GatewayApiInterceptor.ROOT + "/Session/Login" ;

    private OriginCheck() {}

    static boolean passes( HttpServletRequest request ) {
        boolean isWebSocket = "websocket".equalsIgnoreCase( request.getHeader( "Upgrade" ) ) ;
        if( READS.contains( request.getMethod() ) && !isWebSocket ) return true ;
        String origin = request.getHeader( "Origin" ) ;
        if( !hasSession( request ) && !request.getRequestURI().equals( LOGIN ) ) {
            // Nothing to misuse. But a browser lets any site read a WebSocket, other than an answer
            if( !isWebSocket || origin == null ) return true ;
        }
        return ownAddress( request ).equalsIgnoreCase( origin ) ;
    }

    private static boolean hasSession( HttpServletRequest request ) {
        if( request.getCookies() == null ) return false ;
        for( Cookie cookie : request.getCookies() ) {
            if( cookie.getName().endsWith( SessionUsers.COOKIE ) ) return true ;
        }
        return false ;
    }

    // The scheme counts too: http on this host is somebody else
    private static String ownAddress( HttpServletRequest request ) {
        String scheme = request.getHeader( "X-Forwarded-Proto" ) ;
        return ( scheme == null ? request.getScheme() : scheme ) + "://" + request.getHeader( "Host" ) ;
    }
}
