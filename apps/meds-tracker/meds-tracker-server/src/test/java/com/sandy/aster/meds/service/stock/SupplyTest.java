package com.sandy.aster.meds.service.stock;

import com.sandy.aster.meds.dao.regimen.DayPattern;
import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.dao.stock.EntryKind;
import com.sandy.aster.meds.dao.stock.StockEntry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sandy.aster.meds.service.Samples.count;
import static com.sandy.aster.meds.service.Samples.daily;
import static com.sandy.aster.meds.service.Samples.day;
import static com.sandy.aster.meds.service.Samples.entry;
import static com.sandy.aster.meds.service.Samples.n;
import static org.assertj.core.api.Assertions.assertThat;

class SupplyTest {

    private static final List<Regimen> ONE_A_DAY = List.of( daily( "1", "2026-01-01", null ) ) ;

    private Supply supply( String today, List<Regimen> regimens, StockEntry... entries ) {
        return new Supply( List.of( entries ), regimens, List.of(), day( today ) ) ;
    }

    @Test
    void goesDownFromTheLastCount() {
        Supply s = supply( "2027-01-11", ONE_A_DAY, count( "2026-12-01", "99" ), count( "2027-01-01", "30" ) ) ;
        assertThat( s.left() ).isEqualByComparingTo( "20" ) ;
        assertThat( s.runsOut() ).isEqualTo( day( "2027-01-31" ) ) ;
        assertThat( s.lastCounted() ).isEqualTo( day( "2027-01-01" ) ) ;
    }

    @Test
    void aCountIsBeforeTheDosesOfItsDay() {
        assertThat( supply( "2027-01-01", ONE_A_DAY, count( "2027-01-01", "30" ) ).left() ).isEqualByComparingTo( "30" ) ;
        assertThat( supply( "2027-01-02", ONE_A_DAY, count( "2027-01-01", "30" ) ).left() ).isEqualByComparingTo( "29" ) ;
    }

    @Test
    void addsAndRemovesSinceTheCount() {
        Supply s = supply( "2027-01-11", ONE_A_DAY, count( "2027-01-01", "30" ),
                           entry( EntryKind.RECEIVED, "2027-01-04", "15" ), entry( EntryKind.DISCARDED, "2027-01-05", "-2" ) ) ;
        assertThat( s.left() ).isEqualByComparingTo( "33" ) ;
        assertThat( s.lastReceived() ).isEqualTo( day( "2027-01-04" ) ) ;
    }

    @Test
    void onOneDayTheOrderOfEntriesMatters() {
        assertThat( supply( "2027-01-01", ONE_A_DAY, count( "2027-01-01", "5" ),
                            entry( EntryKind.RECEIVED, "2027-01-01", "15" ) ).left() ).isEqualByComparingTo( "20" ) ;
        assertThat( supply( "2027-01-01", ONE_A_DAY, entry( EntryKind.RECEIVED, "2027-01-01", "15" ),
                            count( "2027-01-01", "5" ) ).left() ).isEqualByComparingTo( "5" ) ;
    }

    @Test
    void isNeverBelowZero() {
        // Empty on the 3rd, so that what comes on the 10th is there in full
        Supply s = supply( "2027-01-11", ONE_A_DAY, count( "2027-01-01", "2" ),
                           entry( EntryKind.RECEIVED, "2027-01-10", "15" ) ) ;
        assertThat( s.left() ).isEqualByComparingTo( "14" ) ;
    }

    @Test
    void twoPeopleShareAStock() {
        Supply s = supply( "2027-01-01", List.of( daily( "1", "2026-01-01", null ), daily( "0.5", "2026-01-01", null ) ),
                           count( "2027-01-01", "30" ) ) ;
        assertThat( s.runsOut() ).isEqualTo( day( "2027-01-21" ) ) ;
    }

    @Test
    void aNewDoseCountsFromItsDay() {
        Supply s = supply( "2027-01-11", List.of( daily( "1", "2026-01-01", "2027-01-05" ), daily( "2", "2027-01-06", null ) ),
                           count( "2027-01-01", "30" ) ) ;
        assertThat( s.left() ).isEqualByComparingTo( "15" ) ;
    }

    @Test
    void someDays() {
        Regimen sundays = daily( "1", "2026-06-01", null ) ;
        sundays.setDayPattern( DayPattern.WEEKDAYS ) ;
        sundays.setWeekdays( "SUN" ) ;
        // 3, 10, 17, 24 and 31 January
        assertThat( supply( "2027-01-01", List.of( sundays ), count( "2027-01-01", "4" ) )
                .needed( day( "2027-01-01" ), day( "2027-02-01" ) ) ).isEqualByComparingTo( "5" ) ;

        Regimen everyThird = daily( "1", "2027-01-02", null ) ;
        everyThird.setDayPattern( DayPattern.INTERVAL ) ;
        everyThird.setIntervalDays( 3 ) ;
        // 2, 5 and 8 January
        assertThat( supply( "2027-01-01", List.of( everyThird ) )
                .needed( day( "2027-01-01" ), day( "2027-01-11" ) ) ).isEqualByComparingTo( "3" ) ;
    }

    @Test
    void onceAMonth() {
        Regimen last = daily( "1", "2027-01-15", null ) ;
        last.setDayPattern( DayPattern.MONTHLY ) ;
        last.setMonthDay( 31 ) ;
        // 31 January, 28 February, 31 March and 30 April
        Supply s = supply( "2027-01-01", List.of( last ), count( "2027-01-01", "3" ) ) ;
        assertThat( s.needed( day( "2027-01-01" ), day( "2027-05-01" ) ) ).isEqualByComparingTo( "4" ) ;
        assertThat( s.on( day( "2027-02-28" ) ) ).isEqualByComparingTo( "2" ) ;
        assertThat( s.on( day( "2027-03-01" ) ) ).isEqualByComparingTo( "1" ) ;
        assertThat( s.runsOut() ).isEqualTo( day( "2027-04-30" ) ) ;

        // Before its first day, nothing is taken
        last.setMonthDay( 14 ) ;
        assertThat( s.needed( day( "2027-01-01" ), day( "2027-02-14" ) ) ).isEqualByComparingTo( "0" ) ;
    }

    @Test
    void whatIsOnTheWayCountsWhenItArrives() {
        Supply s = new Supply( List.of( count( "2027-01-01", "5" ) ), ONE_A_DAY,
                               List.of( new Supply.Arrival( day( "2027-01-04" ), n( "15" ) ) ), day( "2027-01-01" ) ) ;
        assertThat( s.left() ).isEqualByComparingTo( "5" ) ;
        assertThat( s.onTheWay() ).isEqualByComparingTo( "15" ) ;
        assertThat( s.on( day( "2027-01-03" ) ) ).isEqualByComparingTo( "3" ) ;
        assertThat( s.on( day( "2027-01-04" ) ) ).isEqualByComparingTo( "17" ) ;
        assertThat( s.runsOut() ).isEqualTo( day( "2027-01-21" ) ) ;
    }

    @Test
    void theStockAloneEndsBeforeWhatIsOnTheWay() {
        Supply s = new Supply( List.of( count( "2027-01-01", "5" ) ), ONE_A_DAY,
                               List.of( new Supply.Arrival( day( "2027-01-04" ), n( "15" ) ) ), day( "2027-01-01" ) ) ;
        assertThat( s.stockRunsOut() ).isEqualTo( day( "2027-01-06" ) ) ;
        assertThat( s.nextArrival() ).isEqualTo( day( "2027-01-04" ) ) ;
        assertThat( s.runsOutAfterArrival() ).isEqualTo( s.runsOut() ).isEqualTo( day( "2027-01-21" ) ) ;
    }

    @Test
    void aGapUntilTheDelivery() {
        Supply s = new Supply( List.of( count( "2027-01-01", "2" ) ), ONE_A_DAY,
                               List.of( new Supply.Arrival( day( "2027-01-06" ), n( "15" ) ) ), day( "2027-01-01" ) ) ;
        assertThat( s.stockRunsOut() ).isEqualTo( s.runsOut() ).isEqualTo( day( "2027-01-03" ) ) ;
        assertThat( s.runsOutAfterArrival() ).isEqualTo( day( "2027-01-21" ) ) ;
    }

    @Test
    void nothingIsOnTheWay() {
        Supply s = supply( "2027-01-01", ONE_A_DAY, count( "2027-01-01", "5" ) ) ;
        assertThat( s.stockRunsOut() ).isEqualTo( s.runsOut() ) ;
        assertThat( s.nextArrival() ).isNull() ;
        assertThat( s.runsOutAfterArrival() ).isNull() ;
    }

    @Test
    void anOverdueDeliveryIsExpectedTomorrow() {
        Supply s = new Supply( List.of( count( "2027-01-09", "1" ) ), ONE_A_DAY,
                               List.of( new Supply.Arrival( day( "2027-01-04" ), n( "15" ) ) ), day( "2027-01-10" ) ) ;
        assertThat( s.left() ).isEqualByComparingTo( "0" ) ;
        assertThat( s.on( day( "2027-01-11" ) ) ).isEqualByComparingTo( "15" ) ;
        assertThat( s.runsOut() ).isEqualTo( day( "2027-01-10" ) ) ;
    }

    @Test
    void nobodyTakesIt() {
        Supply s = supply( "2027-01-11", List.of( daily( "1", "2026-01-01", "2027-01-05" ) ), count( "2027-01-01", "30" ) ) ;
        assertThat( s.isInUse() ).isFalse() ;
        assertThat( s.left() ).isEqualByComparingTo( "25" ) ;
        assertThat( s.runsOut() ).isNull() ;
    }

    @Test
    void notCountedYet() {
        assertThat( supply( "2027-01-01", ONE_A_DAY ).isKnown() ).isFalse() ;
    }
}
