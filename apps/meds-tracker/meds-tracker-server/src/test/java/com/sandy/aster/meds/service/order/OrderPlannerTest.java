package com.sandy.aster.meds.service.order;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.regimen.DayPattern;
import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.service.stock.StockedMedicine;
import com.sandy.aster.meds.service.stock.Supply;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static com.sandy.aster.meds.service.Samples.count;
import static com.sandy.aster.meds.service.Samples.daily;
import static com.sandy.aster.meds.service.Samples.day;
import static com.sandy.aster.meds.service.Samples.medicine;
import static com.sandy.aster.meds.service.Samples.n;
import static com.sandy.aster.meds.service.Samples.supply;
import static org.assertj.core.api.Assertions.assertThat;

/** With the examples of feature-design.md. */
class OrderPlannerTest {

    private static final Schedule FIRST = new Schedule( 1, 3, 7, 7 ) ;

    private Plan monthly( String today, String orderDate, StockedMedicine m ) {
        return new OrderPlanner( FIRST, day( today ) ).monthly( day( orderDate ), List.of( m ), Map.of() ) ;
    }

    private Plan early( String today, String orderDate, StockedMedicine m ) {
        return new OrderPlanner( FIRST, day( today ) ).early( day( orderDate ), List.of( m ), Map.of() ) ;
    }

    @ParameterizedTest
    @CsvSource( { "2027-01-01, 12, 41, 2", "2027-02-01, 11, 38, 2", "2027-03-01, 13, 41, 2", "2027-01-01, 41, 41, 0",
                  "2027-01-01, 40, 41, 0" } )
    void aTabletADay( String orderDay, String stock, String needed, int packs ) {
        Plan.Line line = monthly( orderDay, orderDay, medicine( Form.TABLET, "15", supply( orderDay, stock, "1" ) ) )
                .lines().getFirst() ;
        assertThat( line.needed() ).isEqualByComparingTo( needed ) ;
        assertThat( line.suggested() ).isEqualTo( packs ) ;
    }

    /** One on the 20th: none is left for January, one lasts until 20 February. */
    @ParameterizedTest
    @CsvSource( { "0, 1, 2027-05-20", "1, 0, 2027-02-20" } )
    void aTabletAMonth( String stock, int packs, String end ) {
        Regimen monthly = daily( "1", "2026-06-01", null ) ;
        monthly.setDayPattern( DayPattern.MONTHLY ) ;
        monthly.setMonthDay( 20 ) ;
        Supply supply = new Supply( List.of( count( "2027-01-01", stock ) ), List.of( monthly ), List.of(), day( "2027-01-01" ) ) ;
        Plan.Line line = monthly( "2027-01-01", "2027-01-01", medicine( Form.TABLET, "4", supply ) ).lines().getFirst() ;
        assertThat( line.needed() ).isEqualByComparingTo( "1" ) ;
        assertThat( line.suggested() ).isEqualTo( packs ) ;
        assertThat( line.lastsUntil() ).isEqualTo( day( end ) ) ;
    }

    /** All aim at 11 February, and the next order arrives on 4 February. */
    @ParameterizedTest
    @CsvSource( {
            // One less ends 6 days before it, and one more 9 days after it
            "15, 5, 2, 2027-02-05", "15, 20, 1, 2027-02-05",
            // One less is too early for the delivery
            "15, 3, 3, 2027-02-18",
            // One more is closer, and both are as close
            "10, 5, 4, 2027-02-15", "10, 6, 3, 2027-02-06", "5, 0, 8, 2027-02-10",
            // Exactly on the day of the delivery is enough
            "30, 4, 1, 2027-02-04", "30, 3, 2, 2027-03-05" } )
    void allMedicinesEndCloseToTheSameDay( String pack, String stock, int packs, String end ) {
        Plan.Line line = monthly( "2027-01-01", "2027-01-01", medicine( Form.TABLET, pack, supply( "2027-01-01", stock, "1" ) ) )
                .lines().getFirst() ;
        assertThat( line.suggested() ).isEqualTo( packs ) ;
        assertThat( line.lastsUntil() ).isEqualTo( day( end ) ) ;
    }

    @ParameterizedTest
    @CsvSource( { "TABLET, 15, 1, 12, 41, 2", "SYRUP, 200, 10, 150, 410, 1", "SPRAY, 120, 4, 60, 164, 1" } )
    void eachForm( Form form, String pack, String dose, String stock, String needed, int packs ) {
        Plan.Line line = monthly( "2027-01-01", "2027-01-01",
                                  medicine( form, pack, supply( "2027-01-01", stock, dose ) ) ).lines().getFirst() ;
        assertThat( line.needed() ).isEqualByComparingTo( needed ) ;
        assertThat( line.suggested() ).isEqualTo( packs ) ;
    }

    @Test
    void calculatesWithTheStockOfTheOrderDay() {
        Plan plan = monthly( "2027-01-25", "2027-02-01", medicine( Form.TABLET, "15", supply( "2027-01-25", "18", "1" ) ) ) ;
        assertThat( plan.arrivesOn() ).isEqualTo( day( "2027-02-04" ) ) ;
        assertThat( plan.coversUntil() ).isEqualTo( day( "2027-03-11" ) ) ;
        Plan.Line line = plan.lines().getFirst() ;
        assertThat( line.left() ).isEqualByComparingTo( "11" ) ;
        assertThat( line.runsOut() ).isEqualTo( day( "2027-02-12" ) ) ;
        assertThat( line.buyBy() ).isEqualTo( day( "2027-02-09" ) ) ;
        // 11 + 30 days from 1 February
        assertThat( line.lastsUntil() ).isEqualTo( day( "2027-03-14" ) ) ;
    }

    @Test
    void aLateOrderCoversTheSameDays() {
        Plan plan = monthly( "2027-02-05", "2027-02-01", medicine( Form.TABLET, "15", supply( "2027-02-05", "7", "1" ) ) ) ;
        assertThat( plan.buyOn() ).isEqualTo( day( "2027-02-05" ) ) ;
        assertThat( plan.coversUntil() ).isEqualTo( day( "2027-03-11" ) ) ;
        assertThat( plan.lines().getFirst().needed() ).isEqualByComparingTo( "34" ) ;
    }

    @Test
    void whatIsOnTheWayIsNotBoughtAgain() {
        Supply s = new Supply( List.of( count( "2027-02-01", "11" ) ), List.of( daily( "1", "2026-01-01", null ) ),
                               List.of( new Supply.Arrival( day( "2027-02-03" ), n( "15" ) ) ), day( "2027-02-01" ) ) ;
        Plan.Line line = monthly( "2027-02-01", "2027-02-01", medicine( Form.TABLET, "15", s ) ).lines().getFirst() ;
        assertThat( line.onTheWay() ).isEqualByComparingTo( "15" ) ;
        assertThat( line.suggested() ).isEqualTo( 1 ) ;
        assertThat( line.lastsUntil() ).isEqualTo( day( "2027-03-14" ) ) ;
    }

    @Test
    void nothingIsBoughtForTheTimeAfterTheLastDay() {
        Supply s = new Supply( List.of( count( "2027-01-01", "5" ) ), List.of( daily( "1", "2026-01-01", "2027-01-10" ) ),
                               List.of(), day( "2027-01-01" ) ) ;
        Plan.Line line = monthly( "2027-01-01", "2027-01-01", medicine( Form.TABLET, "15", s ) ).lines().getFirst() ;
        assertThat( line.needed() ).isEqualByComparingTo( "10" ) ;
        assertThat( line.suggested() ).isEqualTo( 1 ) ;
    }

    @Test
    void buysEarlyWhatRunsOutBeforeTheOrderArrives() {
        Plan plan = early( "2027-01-25", "2027-02-01", medicine( Form.TABLET, "15", supply( "2027-01-25", "5", "1" ) ) ) ;
        Plan.Line line = plan.lines().getFirst() ;
        assertThat( line.runsOut() ).isEqualTo( day( "2027-01-30" ) ) ;
        assertThat( line.buyBy() ).isEqualTo( day( "2027-01-27" ) ) ;
        // Until 11 February: 17 days, less the 5 that are left
        assertThat( line.needed() ).isEqualByComparingTo( "17" ) ;
        assertThat( line.suggested() ).isEqualTo( 1 ) ;
    }

    @ParameterizedTest
    // It arrives on 4 February
    @CsvSource( { "9, 1", "10, 0", "11, 0" } )
    void earlyOnlyIfItMust( String stock, int lines ) {
        assertThat( early( "2027-01-25", "2027-02-01", medicine( Form.TABLET, "15", supply( "2027-01-25", stock, "1" ) ) )
                .lines() ).hasSize( lines ) ;
    }

    @Test
    void nothingIsEarlyOnTheOrderDay() {
        assertThat( early( "2027-02-01", "2027-02-01", medicine( Form.TABLET, "15", supply( "2027-02-01", "1", "1" ) ) )
                .lines() ).isEmpty() ;
    }

    @Test
    void nothingIsEarlyUntilItIsCounted() {
        Supply s = new Supply( List.of(), List.of( daily( "1", "2026-01-01", null ) ), List.of(), day( "2027-01-25" ) ) ;
        assertThat( early( "2027-01-25", "2027-02-01", medicine( Form.TABLET, "15", s ) ).lines() ).isEmpty() ;
    }

    @Test
    void orderDays() {
        Schedule s = new Schedule( 28, 3, 7, 7 ) ;
        assertThat( s.lastOrderDay( day( "2027-03-27" ) ) ).isEqualTo( day( "2027-02-28" ) ) ;
        assertThat( s.lastOrderDay( day( "2027-03-28" ) ) ).isEqualTo( day( "2027-03-28" ) ) ;
        assertThat( s.nextOrderDay( day( "2027-02-28" ) ) ).isEqualTo( day( "2027-03-28" ) ) ;
        assertThat( s.nextOrderDay( day( "2026-12-28" ) ) ).isEqualTo( day( "2027-01-28" ) ) ;
    }
}
