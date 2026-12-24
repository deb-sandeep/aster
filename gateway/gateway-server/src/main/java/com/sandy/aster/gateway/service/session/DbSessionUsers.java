package com.sandy.aster.gateway.service.session;

import com.sandy.aster.gateway.service.audit.AuditService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Finds the user of a request by the session cookie. */
@Component
@Conditional( DevLogin.Off.class )
public class DbSessionUsers implements SessionUsers {

    private final SessionService sessions ;
    private final AuditService audit ;
    private final boolean secure ;
    private final String cookieName ;

    /** @param secure False only in development, where there is no HTTPS */
    public DbSessionUsers( SessionService sessions, AuditService audit,
                           @Value( "${aster.gateway.secure-cookie:true}" ) boolean secure ) {
        this.sessions = sessions ;
        this.audit = audit ;
        this.secure = secure ;
        // The prefix makes browsers refuse such a cookie from anywhere but HTTPS on this host
        this.cookieName = ( secure ? "__Host-" : "" ) + COOKIE ;
    }

    @Override
    public Optional<GatewayUser> find( HttpServletRequest request ) {
        return findActive( request ).map( SessionService.Active::user ) ;
    }

    public Optional<SessionService.Active> findActive( HttpServletRequest request ) {
        if( request.getCookies() == null ) return Optional.empty() ;
        for( Cookie cookie : request.getCookies() ) {
            if( cookie.getName().equals( cookieName ) ) return sessions.find( cookie.getValue() ) ;
        }
        return Optional.empty() ;
    }

    public void setCookie( HttpServletResponse response, String token ) {
        setCookie( response, token, SessionService.MAX_AGE.toSeconds() ) ;
    }

    @Override
    public void logout( HttpServletRequest request, HttpServletResponse response ) {
        findActive( request ).ifPresent( a -> {
            sessions.end( a.user().id(), a.sessionId() ) ;
            audit.record( a.user().id(), a.user().loginName(), "LOGOUT", null, AuditService.OK, null ) ;
        } ) ;
        setCookie( response, "", 0 ) ;
    }

    private void setCookie( HttpServletResponse response, String value, long maxAge ) {
        response.addHeader( "Set-Cookie", cookieName + "=" + value + "; Path=/; Max-Age=" + maxAge +
                                          "; HttpOnly; SameSite=Lax" + ( secure ? "; Secure" : "" ) ) ;
    }
}
