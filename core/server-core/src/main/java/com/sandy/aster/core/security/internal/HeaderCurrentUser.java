package com.sandy.aster.core.security.internal;

import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads the user from the headers set by the gateway. They can be trusted
 * because servers accept connections only from their own machine, and the
 * gateway removes any such headers sent by a browser.
 */
public class HeaderCurrentUser implements CurrentUser {

    public static final String ID_HEADER = "X-Aster-User-Id" ;
    public static final String NAME_HEADER = "X-Aster-User" ;
    public static final String ROLES_HEADER = "X-Aster-Roles" ;

    // Stands in when there are no headers. Null outside development.
    private final AsterUser devUser ;

    public HeaderCurrentUser( AsterUser devUser ) {
        this.devUser = devUser ;
    }

    @Override
    public Optional<AsterUser> get() {
        if( !( RequestContextHolder.getRequestAttributes()
                       instanceof ServletRequestAttributes attrs ) ) {
            return Optional.empty() ;
        }

        HttpServletRequest request = attrs.getRequest() ;
        String id = request.getHeader( ID_HEADER ) ;
        String name = request.getHeader( NAME_HEADER ) ;
        if( id == null || name == null ) {
            return Optional.ofNullable( devUser ) ;
        }
        return Optional.of( new AsterUser( Long.parseLong( id ), name,
                                           parseRoles( request.getHeader( ROLES_HEADER ) ) ) ) ;
    }

    private Set<String> parseRoles( String header ) {
        if( header == null ) return Set.of() ;
        return Arrays.stream( header.split( "," ) )
                .map( String::trim )
                .filter( r -> !r.isEmpty() )
                .collect( Collectors.toUnmodifiableSet() ) ;
    }
}
