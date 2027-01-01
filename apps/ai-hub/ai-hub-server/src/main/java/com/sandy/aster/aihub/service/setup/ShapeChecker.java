package com.sandy.aster.aihub.service.setup;

import tools.jackson.databind.JsonNode;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Finds where a text that somebody edited doesn't have the form of a
 * configuration, in words that need no knowledge of Java. SetupChecker then
 * looks at the values.
 */
final class ShapeChecker {

    private static final int MAX_TYPOS = 2 ;

    private final List<String> problems = new ArrayList<>() ;

    private ShapeChecker() {}

    /** @param type A record. Its parts are records, maps, lists, enums and simple values */
    static List<String> check( JsonNode json, Class<?> type ) {
        ShapeChecker c = new ShapeChecker() ;
        if( json.isObject() ) c.group( "", json, type ) ;
        else c.problems.add( "The configuration must be a group in { }" ) ;
        return c.problems ;
    }

    private void value( String at, JsonNode json, Type type ) {
        if( type instanceof ParameterizedType p ) {
            Type[] of = p.getActualTypeArguments() ;
            if( p.getRawType() == Map.class ) map( at, json, of[ 1 ] ) ;
            else list( at, json, of[ 0 ] ) ;
            return ;
        }
        Class<?> c = (Class<?>)type ;
        if( c.isRecord() ) {
            if( json.isObject() ) group( at, json, c ) ;
            else add( at, "must be a group in { }" ) ;
        }
        else if( c.isEnum() ) {
            List<String> names = Arrays.stream( c.getEnumConstants() ).map( e -> ( (Enum<?>)e ).name() ).toList() ;
            if( !json.isString() || !names.contains( json.asString() ) ) {
                add( at, "must be " + names.stream().map( ShapeChecker::quoted ).collect( Collectors.joining( " or " ) ) ) ;
            }
        }
        else if( c == String.class ) {
            if( !json.isString() ) add( at, "must be a text in double quotes" ) ;
        }
        else if( c == boolean.class || c == Boolean.class ) {
            if( !json.isBoolean() ) add( at, "must be true or false, without quotes" ) ;
        }
        else if( c == int.class || c == Integer.class ) {
            if( !json.isIntegralNumber() ) add( at, "must be a whole number, without quotes" ) ;
            else if( !json.canConvertToInt() ) add( at, "is too large" ) ;
        }
        else if( c == Double.class || c == BigDecimal.class ) {
            if( !json.isNumber() ) add( at, "must be a number, without quotes" ) ;
        }
        else throw new IllegalStateException( "No check for " + c ) ;
    }

    private void group( String at, JsonNode json, Class<?> type ) {
        Set<String> missing = new LinkedHashSet<>() ;
        List<String> known = new ArrayList<>() ;
        for( RecordComponent part : type.getRecordComponents() ) {
            String name = part.getName() ;
            known.add( name ) ;
            JsonNode value = json.get( name ) ;
            if( value != null && !value.isNull() ) value( place( at, name ), value, part.getGenericType() ) ;
            // The others may be left out
            else if( part.getType().isPrimitive() ) missing.add( name ) ;
        }
        for( String name : json.propertyNames() ) {
            if( known.contains( name ) ) continue ;
            String meant = known.stream().filter( k -> !json.has( k ) && isLike( k, name ) ).findFirst().orElse( null ) ;
            missing.remove( meant ) ;
            add( at, "has an unknown setting " + quoted( name ) + ( meant == null ? "" : ". Did you mean " + quoted( meant ) + "?" ) ) ;
        }
        missing.forEach( name -> add( at, "lacks the setting " + quoted( name ) ) ) ;
    }

    private void map( String at, JsonNode json, Type of ) {
        if( !json.isObject() ) add( at, "must be a group in { }" ) ;
        else json.propertyNames().forEach( name -> value( place( at, name ), json.get( name ), of ) ) ;
    }

    private void list( String at, JsonNode json, Type of ) {
        if( !json.isArray() ) {
            add( at, "must be a list in [ ]" ) ;
            return ;
        }
        for( int i = 0 ; i < json.size() ; i++ ) value( at + ", entry " + ( i + 1 ) + ",", json.get( i ), of ) ;
    }

    private static String place( String at, String name ) { return at.isEmpty() ? name : at + "." + name ; }

    private static String quoted( String name ) { return '"' + name + '"' ; }

    private void add( String at, String problem ) { problems.add( ( at.isEmpty() ? "The configuration" : at ) + " " + problem ) ; }

    /** The same but for a few typing errors. Short names have to be closer. */
    private static boolean isLike( String known, String typed ) {
        return distance( known.toLowerCase(), typed.toLowerCase() ) <= Math.min( MAX_TYPOS, ( known.length() - 1 ) / 2 ) ;
    }

    /** How many letters have to be added, removed or replaced. */
    private static int distance( String a, String b ) {
        int[] row = new int[ b.length() + 1 ] ;
        for( int j = 0 ; j <= b.length() ; j++ ) row[ j ] = j ;
        for( int i = 1 ; i <= a.length() ; i++ ) {
            int diagonal = row[ 0 ] ;
            row[ 0 ] = i ;
            for( int j = 1 ; j <= b.length() ; j++ ) {
                int above = row[ j ] ;
                int replaced = diagonal + ( a.charAt( i - 1 ) == b.charAt( j - 1 ) ? 0 : 1 ) ;
                row[ j ] = Math.min( replaced, Math.min( above, row[ j - 1 ] ) + 1 ) ;
                diagonal = above ;
            }
        }
        return row[ b.length() ] ;
    }
}
