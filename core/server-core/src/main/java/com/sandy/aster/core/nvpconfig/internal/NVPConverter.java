package com.sandy.aster.core.nvpconfig.internal;

import org.springframework.util.ClassUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/** Converts settings to and from their saved text. Dates are in ISO format. */
public final class NVPConverter {

    private NVPConverter() {}

    public static String toText( Object value ) {
        return switch( value ) {
            case null            -> throw new IllegalArgumentException( "A setting can't be null" ) ;
            case String[] array  -> String.join( ",", array ) ;
            case Collection<?> c -> c.stream().map( String::valueOf )
                                              .collect( Collectors.joining( "," ) ) ;
            default              -> value.toString() ;
        } ;
    }

    /** @throws IllegalArgumentException if the text doesn't fit the type */
    public static Object fromText( String text, Class<?> type ) {
        Class<?> t = ClassUtils.resolvePrimitiveIfNecessary( type ) ;
        try {
            if( t == String.class )        return text ;
            if( t == Integer.class )       return Integer.valueOf( text.trim() ) ;
            if( t == Long.class )          return Long.valueOf( text.trim() ) ;
            if( t == Double.class )        return Double.valueOf( text.trim() ) ;
            if( t == Boolean.class )       return toBoolean( text.trim() ) ;
            if( t == LocalDate.class )     return LocalDate.parse( text.trim() ) ;
            if( t == LocalTime.class )     return LocalTime.parse( text.trim() ) ;
            if( t == LocalDateTime.class ) return LocalDateTime.parse( text.trim() ) ;
            if( t == List.class )          return toList( text ) ;
            if( t == String[].class )      return toList( text ).toArray( String[]::new ) ;
        }
        catch( RuntimeException e ) {
            throw new IllegalArgumentException(
                    "'" + text + "' is not a valid " + t.getSimpleName(), e ) ;
        }
        throw new IllegalArgumentException( "Unsupported setting type " + type.getName() ) ;
    }

    // Boolean.valueOf would quietly turn a typo into false
    private static Boolean toBoolean( String text ) {
        if( "true".equalsIgnoreCase( text ) )  return true ;
        if( "false".equalsIgnoreCase( text ) ) return false ;
        throw new IllegalArgumentException( "Neither true nor false" ) ;
    }

    private static List<String> toList( String text ) {
        return Arrays.stream( text.split( "," ) )
                     .map( String::trim )
                     .filter( s -> !s.isEmpty() )
                     .toList() ;
    }
}
