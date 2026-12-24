package com.sandy.aster.gateway.service.session;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Lets a developer be anybody, without a password. A deployed server refuses
 * to start with the dev profile.
 */
@Component
@Profile( "dev" )
public class DevSessionUsers implements SessionUsers {

    public static final String USER = "user" ;
    public static final String OPERATOR = "operator" ;

    @Override
    public Optional<GatewayUser> get( HttpServletRequest request ) {
        if( request.getCookies() == null ) return Optional.empty() ;
        for( Cookie cookie : request.getCookies() ) {
            if( !cookie.getName().equals( COOKIE ) ) continue ;
            switch( cookie.getValue() ) {
                case USER     -> { return Optional.of( new GatewayUser( 1, USER, "Plain user", false ) ) ; }
                case OPERATOR -> { return Optional.of( new GatewayUser( 2, OPERATOR, "Operator", true ) ) ; }
                default       -> { return Optional.empty() ; }
            }
        }
        return Optional.empty() ;
    }

    /** @param name Any other name than those above is a guest */
    public static String cookieFor( String name ) {
        return COOKIE + "=" + name + "; Path=/; HttpOnly; SameSite=Lax" ;
    }

    @Override
    public void logout( HttpServletResponse response ) {
        response.addHeader( "Set-Cookie", cookieFor( "" ) + "; Max-Age=0" ) ;
    }
}
