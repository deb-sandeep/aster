package com.sandy.aster.meds.service.order;

import java.time.LocalDate;

/**
 * The rhythm of orders.
 *
 * @param orderDay Day of the month, up to 28
 */
public record Schedule( int orderDay, int deliveryDays, int marginDays, int noticeDays ) {

    /** The order day on this day or before it. */
    public LocalDate lastOrderDay( LocalDate day ) {
        LocalDate inMonth = day.withDayOfMonth( orderDay ) ;
        return inMonth.isAfter( day ) ? inMonth.minusMonths( 1 ) : inMonth ;
    }

    /** The one after this day. */
    public LocalDate nextOrderDay( LocalDate day ) {
        return lastOrderDay( day ).plusMonths( 1 ) ;
    }

    /** The first day that an order of this order day needn't last for. */
    public LocalDate coversUntil( LocalDate orderDate ) {
        return nextOrderDay( orderDate ).plusDays( deliveryDays + marginDays ) ;
    }

    public LocalDate arrivalOf( LocalDate placedOn ) {
        return placedOn.plusDays( deliveryDays ) ;
    }
}
