package com.sandy.aster.gateway.service.session;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Spares the database a few queries on every request. Emptied by every change,
 * and an entry lasts a minute at most: bin/aster-create-admin changes users
 * from outside this process.
 */
@Component
public class SessionCache {

    private static final Duration MAX_AGE = Duration.ofMinutes( 1 ) ;
    private static final int MAX_ENTRIES = 1000 ;

    private record Entry( SessionService.Active active, Instant readAt ) {}

    private final Map<String, Entry> entries = new HashMap<>() ;
    private final Clock clock ;
    private long version = 0 ;

    public SessionCache() {
        this( Clock.systemUTC() ) ;
    }

    SessionCache( Clock clock ) {
        this.clock = clock ;
    }

    synchronized Optional<SessionService.Active> get( String key ) {
        return Optional.ofNullable( entries.get( key ) )
                       .filter( e -> e.readAt().plus( MAX_AGE ).isAfter( clock.instant() ) )
                       .map( Entry::active ) ;
    }

    /** To be asked for before reading what is then put. */
    synchronized long version() {
        return version ;
    }

    /** Does nothing if anything was changed since: the entry could be out of date. */
    synchronized void put( String key, SessionService.Active active, long readAtVersion ) {
        if( version != readAtVersion ) return ;
        if( entries.size() >= MAX_ENTRIES ) entries.clear() ;
        entries.put( key, new Entry( active, clock.instant() ) ) ;
    }

    synchronized void clear() {
        version++ ;
        entries.clear() ;
    }
}
