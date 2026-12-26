package com.sandy.aster.meds.service.order;

import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.order.OrderKind;
import com.sandy.aster.meds.service.stock.StockedMedicine;
import com.sandy.aster.meds.service.stock.Supply;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/** Calculates what to buy. The formulas are explained in feature-design.md. */
public class OrderPlanner {

    private final Schedule schedule ;
    private final LocalDate today ;

    public OrderPlanner( Schedule schedule, LocalDate today ) {
        this.schedule = schedule ;
        this.today = today ;
    }

    /** @param changedPacks Packs that were set by hand, by medicine */
    public Plan monthly( LocalDate orderDate, List<StockedMedicine> medicines, Map<Long, Integer> changedPacks ) {
        LocalDate buyOn = buyOn( orderDate ) ;
        return plan( OrderKind.MONTHLY, orderDate, buyOn, schedule.coversUntil( orderDate ),
                     medicines.stream().filter( m -> m.supply().isInUse() ).toList(), changedPacks ) ;
    }

    /**
     * What runs out before the monthly order can arrive. Nothing if that is
     * due today, since both would arrive on the same day.
     */
    public Plan early( LocalDate orderDate, List<StockedMedicine> medicines, Map<Long, Integer> changedPacks ) {
        LocalDate monthlyArrival = schedule.arrivalOf( buyOn( orderDate ) ) ;
        List<StockedMedicine> tooShort = !orderDate.isAfter( today ) ? List.of() : medicines.stream()
                .filter( m -> m.supply().isKnown() )
                .filter( m -> m.supply().runsOut() != null && m.supply().runsOut().isBefore( monthlyArrival ) )
                .toList() ;
        Plan plan = plan( OrderKind.EARLY, orderDate, today, monthlyArrival.plusDays( schedule.marginDays() ),
                          tooShort, changedPacks ) ;
        // What is on its way can be enough, only late
        return new Plan( plan.kind(), orderDate, today, plan.arrivesOn(), plan.mustLastUntil(),
                         plan.coversUntil(), plan.discountPercent(),
                         plan.lines().stream().filter( l -> l.suggested() > 0 ).toList() ) ;
    }

    private LocalDate buyOn( LocalDate orderDate ) {
        return orderDate.isAfter( today ) ? orderDate : today ;
    }

    private Plan plan( OrderKind kind, LocalDate orderDate, LocalDate buyOn, LocalDate coversUntil,
                       List<StockedMedicine> medicines, Map<Long, Integer> changedPacks ) {
        List<Plan.Line> lines = medicines.stream()
                .map( m -> line( m, buyOn, coversUntil, changedPacks.get( m.medicine().getId() ) ) ).toList() ;
        return new Plan( kind, orderDate, buyOn, schedule.arrivalOf( buyOn ),
                         mustLastUntil( coversUntil ), coversUntil, Plan.USUAL_DISCOUNT, lines ) ;
    }

    /**
     * The packs with which it ends closest to the day that all medicines aim
     * at. That can be one less than would fill the margin, but it never ends
     * before the following order arrives.
     */
    private int suggest( Medicine medicine, Supply supply, BigDecimal missing, LocalDate buyOn, LocalDate coversUntil ) {
        int more = missing.divide( medicine.getPackSize(), 0, RoundingMode.CEILING ).intValueExact() ;
        if( more == 0 ) return 0 ;
        LocalDate endWithLess = lastsUntil( medicine, supply, buyOn, more - 1 ) ;
        if( endWithLess == null ) return more - 1 ;
        if( endWithLess.isBefore( mustLastUntil( coversUntil ) ) ) return more ;
        LocalDate endWithMore = lastsUntil( medicine, supply, buyOn, more ) ;
        boolean isLessCloser = endWithMore == null || ChronoUnit.DAYS.between( endWithLess, coversUntil )
                                                      <= ChronoUnit.DAYS.between( coversUntil, endWithMore ) ;
        return isLessCloser ? more - 1 : more ;
    }

    private LocalDate mustLastUntil( LocalDate coversUntil ) {
        return coversUntil.minusDays( schedule.marginDays() ) ;
    }

    private LocalDate lastsUntil( Medicine medicine, Supply supply, LocalDate buyOn, int packs ) {
        return supply.lastsUntil( buyOn, medicine.getPackSize().multiply( BigDecimal.valueOf( packs ) ) ) ;
    }

    private Plan.Line line( StockedMedicine m, LocalDate buyOn, LocalDate coversUntil, Integer changed ) {
        Medicine medicine = m.medicine() ;
        Supply supply = m.supply() ;
        BigDecimal left = supply.on( buyOn ) ;
        BigDecimal onTheWay = supply.arrivingAfter( buyOn ) ;
        BigDecimal needed = supply.needed( buyOn, coversUntil ) ;
        BigDecimal missing = needed.subtract( left ).subtract( onTheWay ).max( BigDecimal.ZERO ) ;
        int suggested = suggest( medicine, supply, missing, buyOn, coversUntil ) ;
        int packs = changed == null ? suggested : changed ;
        LocalDate runsOut = supply.runsOut() ;
        return new Plan.Line(
                medicine.getId(), medicine.getName(), medicine.getForm(), medicine.getPackType(),
                medicine.getPackSize(), medicine.getPackPrice(), left, onTheWay, needed, suggested, packs,
                runsOut, runsOut == null ? null : runsOut.minusDays( schedule.deliveryDays() ),
                lastsUntil( medicine, supply, buyOn, packs ),
                supply.isKnown() ) ;
    }
}
