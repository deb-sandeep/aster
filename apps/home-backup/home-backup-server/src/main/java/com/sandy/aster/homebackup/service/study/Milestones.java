package com.sandy.aster.homebackup.service.study;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;

/** What there is to be proud of. */
public final class Milestones {

    public enum Kind { CURRENT_STREAK, LONGEST_STREAK, HARDEST_DAY, HARDEST_WEEK, TOTAL_HOURS }

    /** @param value Days of a streak, otherwise hours. Both dates are included */
    public record Milestone( Kind kind, LocalDate from, LocalDate to, double value ) {}

    private static final double HOUR = 3600 ;
    private static final int WEEK = 7 ;
    private static final int HOURS_STEP = 500 ;

    private Milestones() {}

    /** @param days Seconds of study by day, without days that have none */
    public static List<Milestone> of( NavigableMap<LocalDate, Integer> days, LocalDate today ) {
        List<Milestone> all = new ArrayList<>() ;
        if( days.isEmpty() ) return all ;

        Milestone longest = null ;
        Milestone hardestDay = null ;
        Milestone hardestWeek = null ;
        List<Milestone> totals = new ArrayList<>() ;
        LocalDate streakFrom = null ;
        LocalDate previous = null ;
        long total = 0 ;
        for( Map.Entry<LocalDate, Integer> entry : days.entrySet() ) {
            LocalDate day = entry.getKey() ;
            if( previous == null || !previous.plusDays( 1 ).equals( day ) ) streakFrom = day ;
            previous = day ;
            // The later one of two equals: it is the more recent achievement
            Milestone streak = new Milestone( Kind.LONGEST_STREAK, streakFrom, day,
                                              streakFrom.until( day, ChronoUnit.DAYS ) + 1.0 ) ;
            longest = better( longest, streak ) ;
            hardestDay = better( hardestDay, new Milestone( Kind.HARDEST_DAY, day, day, entry.getValue() / HOUR ) ) ;

            LocalDate weekFrom = day.minusDays( WEEK - 1L ) ;
            long week = days.subMap( weekFrom, true, day, true ).values().stream().mapToLong( s -> s ).sum() ;
            hardestWeek = better( hardestWeek, new Milestone( Kind.HARDEST_WEEK, weekFrom, day, week / HOUR ) ) ;

            long before = (long) ( total / HOUR ) / HOURS_STEP ;
            total += entry.getValue() ;
            long now = (long) ( total / HOUR ) / HOURS_STEP ;
            if( now > before ) {
                totals.add( new Milestone( Kind.TOTAL_HOURS, days.firstKey(), day, now * (double) HOURS_STEP ) ) ;
            }
        }
        // Today may still be to come
        if( !previous.isBefore( today.minusDays( 1 ) ) ) {
            all.add( new Milestone( Kind.CURRENT_STREAK, streakFrom, previous,
                                    streakFrom.until( previous, ChronoUnit.DAYS ) + 1.0 ) ) ;
        }
        all.add( longest ) ;
        all.add( hardestDay ) ;
        all.add( hardestWeek ) ;
        all.addAll( totals.reversed() ) ;
        return all ;
    }

    private static Milestone better( Milestone best, Milestone next ) {
        return best == null || next.value() >= best.value() ? next : best ;
    }
}
