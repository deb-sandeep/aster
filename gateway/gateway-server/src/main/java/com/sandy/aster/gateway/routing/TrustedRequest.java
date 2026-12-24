package com.sandy.aster.gateway.routing;

import com.sandy.aster.gateway.service.session.SessionUsers;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A request whose X-Aster-* headers come only from the gateway. Its Cookie
 * header leaves out the gateway's own session, which is no application's
 * business. The gateway itself still sees it, through getCookies().
 */
class TrustedRequest extends HttpServletRequestWrapper {

    private static final String PREFIX = "x-aster-" ;
    private static final String COOKIE = "cookie" ;
    private static final Pattern SESSION = Pattern.compile( "(__Host-)?" + SessionUsers.COOKIE + "=" ) ;

    private final Map<String, String> trusted ;

    /** @param trusted Must ignore case */
    TrustedRequest( HttpServletRequest request, Map<String, String> trusted ) {
        super( request ) ;
        this.trusted = trusted ;
    }

    @Override
    public String getHeader( String name ) {
        List<String> values = valuesOf( name ) ;
        return values.isEmpty() ? null : values.getFirst() ;
    }

    @Override
    public Enumeration<String> getHeaders( String name ) {
        return Collections.enumeration( valuesOf( name ) ) ;
    }

    @Override
    public Enumeration<String> getHeaderNames() {
        List<String> names = new ArrayList<>( trusted.keySet() ) ;
        for( String name : Collections.list( super.getHeaderNames() ) ) {
            if( !isOurs( name ) && !valuesOf( name ).isEmpty() ) names.add( name ) ;
        }
        return Collections.enumeration( names ) ;
    }

    private boolean isOurs( String name ) {
        return name.toLowerCase( Locale.ROOT ).startsWith( PREFIX ) ;
    }

    private List<String> valuesOf( String name ) {
        if( isOurs( name ) ) {
            String value = trusted.get( name ) ;
            return value == null ? List.of() : List.of( value ) ;
        }
        List<String> values = Collections.list( super.getHeaders( name ) ) ;
        if( !name.equalsIgnoreCase( COOKIE ) ) return values ;
        return values.stream().map( this::withoutSession ).filter( v -> !v.isEmpty() ).toList() ;
    }

    private String withoutSession( String cookies ) {
        return Arrays.stream( cookies.split( ";" ) )
                .map( String::trim )
                .filter( c -> !SESSION.matcher( c ).lookingAt() )
                .collect( Collectors.joining( "; " ) ) ;
    }
}
