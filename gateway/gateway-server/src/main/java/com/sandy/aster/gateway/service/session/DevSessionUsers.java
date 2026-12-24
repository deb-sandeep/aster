package com.sandy.aster.gateway.service.session;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * Lets a developer be anybody, without a password. A deployed server refuses
 * to start with the dev profile.
 */
@Component
@Conditional( DevLogin.On.class )
public class DevSessionUsers implements SessionUsers {

    public static final String USER = "user" ;
    public static final String OPERATOR = "operator" ;

    @Override
    public Optional<GatewayUser> find( HttpServletRequest request ) {
        if( request.getCookies() == null ) return Optional.empty() ;
        for( Cookie cookie : request.getCookies() ) {
            if( !cookie.getName().equals( COOKIE ) ) continue ;
            switch( cookie.getValue() ) {
                case USER     -> { return Optional.of( user( 1, USER, "Plain user", false ) ) ; }
                case OPERATOR -> { return Optional.of( user( 2, OPERATOR, "Operator", true ) ) ; }
                default       -> { return Optional.empty() ; }
            }
        }
        return Optional.empty() ;
    }

    private GatewayUser user( long id, String loginName, String displayName, boolean isAdmin ) {
        return new GatewayUser( id, loginName, displayName, isAdmin, false, Map.of() ) ;
    }

    /** @param name Any other name than those above is a guest */
    public static String cookieFor( String name ) {
        return COOKIE + "=" + name + "; Path=/; HttpOnly; SameSite=Lax" ;
    }

    @Override
    public void logout( HttpServletRequest request, HttpServletResponse response ) {
        response.addHeader( "Set-Cookie", cookieFor( "" ) + "; Max-Age=0" ) ;
    }
}
