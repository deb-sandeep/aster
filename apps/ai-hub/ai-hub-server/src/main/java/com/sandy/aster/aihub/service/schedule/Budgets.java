package com.sandy.aster.aihub.service.schedule;

import com.sandy.aster.aihub.service.setup.Bounds;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/** What applications have spent today and this month. Guarded by the scheduler's lock. */
final class Budgets {

    private LocalDate day ;
    private final Map<Long, BigDecimal> today = new HashMap<>() ;
    private final Map<Long, BigDecimal> month = new HashMap<>() ;

    Budgets( LocalDate day ) { this.day = day ; }

    void load( Map<Long, BigDecimal> today, Map<Long, BigDecimal> month ) {
        this.today.putAll( today ) ;
        this.month.putAll( month ) ;
    }

    void add( long appId, BigDecimal cost ) {
        if( cost == null || cost.signum() == 0 ) return ;
        today.merge( appId, cost, BigDecimal::add ) ;
        month.merge( appId, cost, BigDecimal::add ) ;
    }

    void roll( LocalDate now ) {
        if( now.equals( day ) ) return ;
        today.clear() ;
        if( now.getMonthValue() != day.getMonthValue() || now.getYear() != day.getYear() ) month.clear() ;
        day = now ;
    }

    /** Both budgets are needed. One of 0 is spent from the start. */
    boolean isSpent( long appId, Bounds b ) {
        return today( appId ).compareTo( b.dailyBudget() ) >= 0 || month( appId ).compareTo( b.monthlyBudget() ) >= 0 ;
    }

    BigDecimal today( long appId ) { return today.getOrDefault( appId, BigDecimal.ZERO ) ; }

    BigDecimal month( long appId ) { return month.getOrDefault( appId, BigDecimal.ZERO ) ; }

    BigDecimal allToday() { return today.values().stream().reduce( BigDecimal.ZERO, BigDecimal::add ) ; }
}
