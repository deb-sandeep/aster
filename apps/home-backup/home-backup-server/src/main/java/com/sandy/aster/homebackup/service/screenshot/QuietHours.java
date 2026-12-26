package com.sandy.aster.homebackup.service.screenshot;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * The time of day in which the source makes no images.
 *
 * @param from Null if there is no such time. The same goes for both
 * @param to   Can be after midnight
 */
record QuietHours( LocalTime from, LocalTime to ) {

    /** How long it was from one moment to another, without the quiet hours. */
    Duration activeTime( LocalDateTime start, LocalDateTime end ) {
        Duration active = Duration.between( start, end ) ;
        if( from == null || to == null ) return active ;

        // The first one can have begun on the day before
        for( LocalDate day = start.toLocalDate().minusDays( 1 ); !day.isAfter( end.toLocalDate() ); day = day.plusDays( 1 ) ) {
            LocalDateTime begins = day.atTime( from ) ;
            LocalDateTime ends = ( to.isAfter( from ) ? day : day.plusDays( 1 ) ).atTime( to ) ;
            LocalDateTime first = begins.isAfter( start ) ? begins : start ;
            LocalDateTime last = ends.isBefore( end ) ? ends : end ;
            if( first.isBefore( last ) ) active = active.minus( Duration.between( first, last ) ) ;
        }
        return active ;
    }
}
