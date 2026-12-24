package com.sandy.aster.core.job;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * What a job remembers from one run to the next, such as the last date it
 * imported. Saved when a run succeeds. Changes made by a failed run are
 * dropped, except those saved by JobContext.checkpoint().
 */
public class JobState {

    private final Map<String, String> values ;

    public JobState( Map<String, String> values ) {
        this.values = new HashMap<>( values ) ;
    }

    /** A null value removes the key. */
    public void set( String key, Object value ) {
        if( value == null ) values.remove( key ) ;
        else values.put( key, value.toString() ) ;
    }

    // All return null if the key is absent
    public String  getString( String key )  { return values.get( key ) ; }
    public Integer getInteger( String key ) { return get( key, Integer::valueOf ) ; }
    public Long    getLong( String key )    { return get( key, Long::valueOf ) ; }
    public LocalDate getDate( String key )  { return get( key, LocalDate::parse ) ; }
    public Instant getInstant( String key ) { return get( key, Instant::parse ) ; }

    public Map<String, String> asMap() {
        return Map.copyOf( values ) ;
    }

    private <T> T get( String key, Function<String, T> parser ) {
        String value = values.get( key ) ;
        return value == null ? null : parser.apply( value ) ;
    }
}
