package com.sandy.aster.gateway.routing;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.log.RequestId;
import com.sandy.aster.gateway.service.access.PathCheck;
import com.sandy.aster.gateway.service.session.GatewayUser;
import com.sandy.aster.gateway.service.session.SessionUsers;
import com.sandy.aster.gateway.service.session.UserRoles;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

/**
 * Comes before everything else. Refuses odd paths and
 * changes asked for by other web sites, and replaces whatever the
 * browser sent as X-Aster-* headers with the truth. So both the gateway's own
 * code and the applications can trust these headers.
 */
@Slf4j
@Component
@Order( Ordered.HIGHEST_PRECEDENCE )
@RequiredArgsConstructor
public class GatewayRequestFilter extends OncePerRequestFilter {

    private final SessionUsers sessionUsers ;
    private final UserRoles userRoles ;
    private final ObjectMapper mapper ;

    @Override
    protected void doFilterInternal( HttpServletRequest request, HttpServletResponse response,
                                     FilterChain chain ) throws ServletException, IOException {
        String requestId = RequestId.create() ;
        String path = request.getRequestURI() ;
        if( !PathCheck.isPlain( path ) ) {
            log.warn( "Refused path, request {}", requestId ) ;
            refuse( response, HttpServletResponse.SC_BAD_REQUEST, "Invalid path", requestId ) ;
            return ;
        }
        if( !OriginCheck.passes( request ) ) {
            log.warn( "Refused a {} from another site, request {}", request.getMethod(), requestId ) ;
            refuse( response, HttpServletResponse.SC_FORBIDDEN, "You are not allowed to do this", requestId ) ;
            return ;
        }
        // Another site must not show our pages inside its own
        response.setHeader( "Content-Security-Policy", "frame-ancestors 'self'" ) ;

        Map<String, String> headers = new TreeMap<>( String.CASE_INSENSITIVE_ORDER ) ;
        headers.put( RequestId.HEADER, requestId ) ;
        sessionUsers.get( request ).ifPresent( u -> addUser( headers, u, appOf( path ) ) ) ;
        chain.doFilter( new TrustedRequest( request, headers ), response ) ;
    }

    private void addUser( Map<String, String> headers, GatewayUser user, String appId ) {
        headers.put( "X-Aster-User-Id", Long.toString( user.id() ) ) ;
        headers.put( "X-Aster-User", user.loginName() ) ;
        headers.put( "X-Aster-Roles", String.join( ",", userRoles.rolesIn( appId, user ) ) ) ;
    }

    private String appOf( String path ) {
        AppPath app = AppPath.parse( path, AppPath.API ) ;
        if( app == null ) app = AppPath.parse( path, AppPath.FILES ) ;
        return app == null ? UserRoles.GATEWAY : app.appId() ;
    }

    // Too early for core's exception handler
    private void refuse( HttpServletResponse response, int status, String message, String requestId )
            throws IOException {
        response.setStatus( status ) ;
        response.setHeader( RequestId.HEADER, requestId ) ;
        response.setContentType( "application/json" ) ;
        response.getOutputStream().write(
                mapper.writeValueAsBytes( AR.error( message, requestId, null ) ) ) ;
    }
}
