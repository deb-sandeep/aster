package com.sandy.aster.gateway.service.session;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Slows down guessing. Kept in memory: a restart forgives, but doesn't happen at a guesser's wish. */
@Component
public class LoginThrottle {

    private static final int FREE_FAILURES = 5 ;
    private static final long FIRST_WAIT = 5 ;
    private static final long MAX_WAIT = Duration.ofMinutes( 15 ).toSeconds() ;
    private static final Duration FORGET_AFTER = Duration.ofHours( 1 ) ;

    private record Count( int failures, Instant last, Instant blockedUntil ) {}

    private final Map<String, Count> counts = new HashMap<>() ;
    private final Clock clock ;

    public LoginThrottle() {
        this( Clock.systemUTC() ) ;
    }

    LoginThrottle( Clock clock ) {
        this.clock = clock ;
    }

    /**
     * Counts the attempt as failed before the password is checked, so that
     * many at the same time don't slip through.
     */
    public synchronized void attempt( String loginName, String address ) {
        Instant now = clock.instant() ;
        counts.values().removeIf( c -> c.last().plus( FORGET_AFTER ).isBefore( now ) ) ;

        List<String> keys = keys( loginName, address ) ;
        for( String key : keys ) {
            Count c = counts.get( key ) ;
            if( c != null && c.blockedUntil().isAfter( now ) ) {
                throw new TooManyAttemptsException( Duration.between( now, c.blockedUntil() ).toSeconds() + 1 ) ;
            }
        }
        for( String key : keys ) {
            int failures = counts.containsKey( key ) ? counts.get( key ).failures() + 1 : 1 ;
            long wait = failures < FREE_FAILURES ? 0
                      : Math.min( MAX_WAIT, FIRST_WAIT << Math.min( failures - FREE_FAILURES, 10 ) ) ;
            counts.put( key, new Count( failures, now, now.plusSeconds( wait ) ) ) ;
        }
    }

    public synchronized void succeeded( String loginName, String address ) {
        keys( loginName, address ).forEach( counts::remove ) ;
    }

    private List<String> keys( String loginName, String address ) {
        return List.of( "user " + loginName, "address " + address ) ;
    }
}
