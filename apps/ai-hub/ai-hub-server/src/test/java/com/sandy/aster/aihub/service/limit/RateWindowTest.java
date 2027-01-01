package com.sandy.aster.aihub.service.limit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateWindowTest {

    private static final long NOON = 20_000L * 86_400_000 + 43_200_000 ;

    private final RateWindow window = new RateWindow( NOON, 0 ) ;

    @Test
    void spreadsRequestsOverTheMinute() {
        assertThat( window.nextAt( NOON, 20 ) ).isEqualTo( NOON ) ;
        window.record( NOON ) ;
        assertThat( window.nextAt( NOON, 20 ) ).isEqualTo( NOON + 3150 ) ;
        assertThat( window.nextAt( NOON, 0 ) ).isEqualTo( NOON ) ;
    }

    @Test
    void waitsForTheMinuteToEnd() {
        window.record( NOON ) ;
        window.record( NOON + 1000 ) ;
        assertThat( window.nextAt( NOON + 50_000, 2 ) ).isEqualTo( NOON + 60_000 ) ;
    }

    @Test
    void countsTheDayInUtc() {
        RateWindow w = new RateWindow( NOON, 9 ) ;
        assertThat( w.isDayUsedUp( NOON, 10 ) ).isFalse() ;
        w.record( NOON ) ;
        assertThat( w.isDayUsedUp( NOON, 10 ) ).isTrue() ;
        assertThat( w.isDayUsedUp( NOON, 0 ) ).isFalse() ;
        assertThat( RateWindow.nextDay( NOON ) ).isEqualTo( NOON + 43_200_000 ) ;
        assertThat( w.isDayUsedUp( NOON + 43_200_000, 10 ) ).isFalse() ;
    }
}
