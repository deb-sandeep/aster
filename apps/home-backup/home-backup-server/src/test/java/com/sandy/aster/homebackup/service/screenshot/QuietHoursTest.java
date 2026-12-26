package com.sandy.aster.homebackup.service.screenshot;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class QuietHoursTest {

    @ParameterizedTest
    @CsvSource( {
            // The night: from the last image until before the first run
            "01:00, 05:00, 2026-01-31T00:05, 2026-01-31T04:30, PT55M",
            "01:00, 05:00, 2026-01-31T00:05, 2026-01-31T05:30, PT1H25M",
            // Not touched by it
            "01:00, 05:00, 2026-01-31T10:00, 2026-01-31T14:00, PT4H",
            // Within it, and over two nights
            "01:00, 05:00, 2026-01-31T02:00, 2026-01-31T03:00, PT0S",
            "01:00, 05:00, 2026-01-30T00:00, 2026-02-01T00:00, PT40H",
            // Across midnight
            "23:00, 05:00, 2026-01-30T22:00, 2026-01-31T06:00, PT2H",
            "23:00, 05:00, 2026-01-31T01:00, 2026-01-31T06:00, PT1H",
            // None
            ",      ,      2026-01-31T00:00, 2026-01-31T04:00, PT4H"
    } )
    void theyDoNotCount( LocalTime from, LocalTime to, LocalDateTime start, LocalDateTime end, Duration expected ) {
        assertThat( new QuietHours( from, to ).activeTime( start, end ) ).isEqualTo( expected ) ;
    }
}
