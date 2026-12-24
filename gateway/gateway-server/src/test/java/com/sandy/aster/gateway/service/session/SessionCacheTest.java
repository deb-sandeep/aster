package com.sandy.aster.gateway.service.session;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class SessionCacheTest {

    private static final SessionService.Active ACTIVE =
            new SessionService.Active( 1, null, Instant.EPOCH, Instant.EPOCH ) ;

    private Instant now = Instant.parse( "2026-01-01T00:00:00Z" ) ;

    private final SessionCache cache = new SessionCache( new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC ; }
        @Override public Clock withZone( ZoneId zone ) { return this ; }
        @Override public Instant instant() { return now ; }
    } ) ;

    @Test
    void entriesLastAMinute() {
        cache.put( "a", ACTIVE, cache.version() ) ;
        now = now.plusSeconds( 59 ) ;
        assertThat( cache.get( "a" ) ).contains( ACTIVE ) ;
        now = now.plusSeconds( 1 ) ;
        assertThat( cache.get( "a" ) ).isEmpty() ;
    }

    @Test
    void whatWasReadBeforeAChangeIsNotKept() {
        long before = cache.version() ;
        cache.clear() ;
        cache.put( "a", ACTIVE, before ) ;
        assertThat( cache.get( "a" ) ).isEmpty() ;
        cache.put( "a", ACTIVE, cache.version() ) ;
        assertThat( cache.get( "a" ) ).contains( ACTIVE ) ;
        cache.clear() ;
        assertThat( cache.get( "a" ) ).isEmpty() ;
    }
}
