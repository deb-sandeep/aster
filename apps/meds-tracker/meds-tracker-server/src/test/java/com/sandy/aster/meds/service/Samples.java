package com.sandy.aster.meds.service;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.regimen.DayPattern;
import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.dao.stock.EntryKind;
import com.sandy.aster.meds.dao.stock.StockEntry;
import com.sandy.aster.meds.service.stock.StockedMedicine;
import com.sandy.aster.meds.service.stock.Supply;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Short ways to make what the calculations need. */
public final class Samples {

    private static long lastId = 0 ;

    private Samples() {}

    public static LocalDate day( String day ) {
        return LocalDate.parse( day ) ;
    }

    public static BigDecimal n( String number ) {
        return new BigDecimal( number ) ;
    }

    /** Every day, all of it in the morning. */
    public static Regimen daily( String dose, String start, String end ) {
        Regimen r = new Regimen() ;
        r.setMorning( n( dose ) ) ;
        r.setAfternoon( BigDecimal.ZERO ) ;
        r.setEvening( BigDecimal.ZERO ) ;
        r.setNight( BigDecimal.ZERO ) ;
        r.setDayPattern( DayPattern.DAILY ) ;
        r.setStartDate( day( start ) ) ;
        r.setEndDate( end == null ? null : day( end ) ) ;
        return r ;
    }

    public static StockEntry entry( EntryKind kind, String day, String amount ) {
        StockEntry e = new StockEntry() ;
        e.setId( ++lastId ) ;
        e.setKind( kind ) ;
        e.setEntryDate( day( day ) ) ;
        e.setAmount( n( amount ) ) ;
        return e ;
    }

    public static StockEntry count( String day, String amount ) {
        return entry( EntryKind.COUNT, day, amount ) ;
    }

    public static StockedMedicine medicine( Form form, String packSize, Supply supply ) {
        Medicine m = new Medicine() ;
        m.setId( ++lastId ) ;
        m.setName( "Sample " + lastId ) ;
        m.setForm( form ) ;
        m.setPackType( form.getUsualPack() ) ;
        m.setPackSize( n( packSize ) ) ;
        return new StockedMedicine( m, supply ) ;
    }

    public static Supply supply( String today, String counted, String dose ) {
        return new Supply( List.of( count( today, counted ) ), List.of( daily( dose, "2026-01-01", null ) ),
                           List.of(), day( today ) ) ;
    }
}
