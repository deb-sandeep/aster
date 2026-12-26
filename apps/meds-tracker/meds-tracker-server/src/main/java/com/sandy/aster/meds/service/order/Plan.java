package com.sandy.aster.meds.service.order;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.medicine.PackType;
import com.sandy.aster.meds.dao.order.OrderKind;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What to buy, before it is ordered.
 *
 * @param orderDate   The order day it belongs to
 * @param buyOn       The order day, or today if that is over
 * @param arrivesOn   If it is ordered on that day
 * @param mustLastUntil When the following order arrives. Whatever is suggested lasts until then
 * @param coversUntil The same with the margin. Everything should end close to this day
 * @param discountPercent Of the whole order. 0 if there is none
 */
public record Plan( OrderKind kind, LocalDate orderDate, LocalDate buyOn, LocalDate arrivesOn,
                    LocalDate mustLastUntil, LocalDate coversUntil, int discountPercent, List<Line> lines ) {

    /** What the pharmacy usually gives. */
    public static final int USUAL_DISCOUNT = 10 ;

    /**
     * @param packPrice  In rupees. Null if it isn't known
     * @param left       On the day of buying
     * @param onTheWay   Already ordered, and not there by then
     * @param suggested  Packs
     * @param packs      The same, unless it was changed by hand
     * @param runsOut    If nothing is bought. Null if that is far away
     * @param buyBy      The last day on which an order arrives in time. Null if it doesn't run out
     * @param lastsUntil With these packs. Null if that is far away
     * @param counted    If false, nobody has said yet how much there is
     */
    public record Line( long medicineId, String name, Form form, PackType packType, BigDecimal packSize,
                        BigDecimal packPrice,
                        BigDecimal left, BigDecimal onTheWay, BigDecimal needed, int suggested, int packs,
                        LocalDate runsOut, LocalDate buyBy, LocalDate lastsUntil, boolean counted ) {}

    public Plan withDiscount( int percent ) {
        return new Plan( kind, orderDate, buyOn, arrivesOn, mustLastUntil, coversUntil, percent, lines ) ;
    }

    /** Without those of which nothing is bought. */
    public List<Line> linesToBuy() {
        return lines.stream().filter( l -> l.packs() > 0 ).toList() ;
    }
}
