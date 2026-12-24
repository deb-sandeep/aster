package com.sandy.aster.gateway.service.session;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LoginThrottleTest {

    private Instant now = Instant.parse( "2026-01-01T00:00:00Z" ) ;

    private final LoginThrottle throttle = new LoginThrottle( new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC ; }
        @Override public Clock withZone( ZoneId zone ) { return this ; }
        @Override public Instant instant() { return now ; }
    } ) ;

    /** @return Seconds to wait, or 0 if the attempt may go on */
    private long attempt( String name, String address ) {
        try {
            throttle.attempt( name, address ) ;
            return 0 ;
        }
        catch( TooManyAttemptsException e ) {
            return e.getSeconds() ;
        }
    }

    @Test
    void waitsGetLonger() {
        for( int i = 0; i < 5; i++ ) assertThat( attempt( "asha", "a" ) ).isZero() ;
        long[] waits = { 5, 10, 20, 40, 80, 160, 320, 640, 900, 900 } ;
        for( long wait : waits ) {
            assertThat( attempt( "asha", "a" ) ).isEqualTo( wait + 1 ) ;
            now = now.plusSeconds( wait - 1 ) ;
            assertThat( attempt( "asha", "a" ) ).isPositive() ;
            now = now.plusSeconds( 2 ) ;
            assertThat( attempt( "asha", "a" ) ).isZero() ;
        }
    }

    @Test
    void namesAndAddressesCountSeparately() {
        for( int i = 0; i < 5; i++ ) attempt( "asha", "a" + i ) ;
        assertThat( attempt( "asha", "new" ) ).isPositive() ;
        assertThat( attempt( "ravi", "new" ) ).isZero() ;

        for( int i = 0; i < 5; i++ ) attempt( "name" + i, "b" ) ;
        assertThat( attempt( "other", "b" ) ).isPositive() ;
    }

    @Test
    void successAndTimeForgive() {
        for( int i = 0; i < 4; i++ ) attempt( "asha", "a" ) ;
        throttle.succeeded( "asha", "a" ) ;
        for( int i = 0; i < 5; i++ ) assertThat( attempt( "asha", "a" ) ).isZero() ;
        assertThat( attempt( "asha", "a" ) ).isPositive() ;
        now = now.plusSeconds( 3601 ) ;
        assertThat( attempt( "asha", "a" ) ).isZero() ;
    }
}
