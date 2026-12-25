package com.sandy.aster.homebackup.service.study;

import com.sandy.aster.homebackup.service.study.Milestones.Kind;
import com.sandy.aster.homebackup.service.study.Milestones.Milestone;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

class MilestonesTest {

    private static final LocalDate FIRST = LocalDate.of( 2026, 1, 1 ) ;
    private static final int HOUR = 3600 ;

    private final TreeMap<LocalDate, Integer> days = new TreeMap<>() ;

    @Test
    void streaksEndWhereADayIsMissing() {
        for( int day : new int[]{ 0, 1, 2, 3, 5, 6 } ) days.put( FIRST.plusDays( day ), HOUR ) ;

        assertThat( only( Kind.LONGEST_STREAK, 7 ) ).isEqualTo(
                new Milestone( Kind.LONGEST_STREAK, FIRST, FIRST.plusDays( 3 ), 4 ) ) ;
        // Today isn't over yet, so yesterday is enough
        assertThat( only( Kind.CURRENT_STREAK, 7 ).value() ).isEqualTo( 2 ) ;
        assertThat( all( 8 ) ).noneMatch( m -> m.kind() == Kind.CURRENT_STREAK ) ;
    }

    @Test
    void theHardestWeekIsAnySevenDays() {
        for( int day = 0; day < 20; day++ ) days.put( FIRST.plusDays( day ), day >= 5 && day < 12 ? 9 * HOUR : HOUR ) ;
        days.put( FIRST.plusDays( 15 ), 10 * HOUR ) ;

        assertThat( only( Kind.HARDEST_WEEK, 20 ) ).isEqualTo(
                new Milestone( Kind.HARDEST_WEEK, FIRST.plusDays( 5 ), FIRST.plusDays( 11 ), 63 ) ) ;
        assertThat( only( Kind.HARDEST_DAY, 20 ).from() ).isEqualTo( FIRST.plusDays( 15 ) ) ;
    }

    @Test
    void everyFiveHundredHoursCount() {
        for( int day = 0; day < 101; day++ ) days.put( FIRST.plusDays( day ), 10 * HOUR ) ;

        assertThat( all( 101 ).stream().filter( m -> m.kind() == Kind.TOTAL_HOURS ).toList() ).containsExactly(
                new Milestone( Kind.TOTAL_HOURS, FIRST, FIRST.plusDays( 99 ), 1000 ),
                new Milestone( Kind.TOTAL_HOURS, FIRST, FIRST.plusDays( 49 ), 500 ) ) ;
    }

    @Test
    void withoutSessionsThereAreNone() {
        assertThat( all( 0 ) ).isEmpty() ;
    }

    private List<Milestone> all( int today ) {
        return Milestones.of( days, FIRST.plusDays( today ) ) ;
    }

    private Milestone only( Kind kind, int today ) {
        return all( today ).stream().filter( m -> m.kind() == kind ).findFirst().orElseThrow() ;
    }
}
