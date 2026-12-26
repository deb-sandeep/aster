package com.sandy.aster.meds.service.order;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.medicine.PackType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Amounts and days as people write them. */
public final class Wording {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern( "d MMMM", Locale.ENGLISH ) ;

    private Wording() {}

    public static String day( LocalDate day ) {
        return DAY.format( day ) ;
    }

    public static String number( BigDecimal n ) {
        return n.signum() == 0 ? "0" : n.stripTrailingZeros().toPlainString() ;
    }

    /** Such as '12 tablets'. */
    public static String amount( BigDecimal n, Form form ) {
        return number( n ) + " " + ( n.compareTo( BigDecimal.ONE ) == 0 ? form.getUnit() : form.getUnits() ) ;
    }

    /** Such as '2 bottles of 200 ml'. */
    public static String packs( int count, PackType type, BigDecimal size, Form form ) {
        return packs( count, type ) + " of " + amount( size, form ) ;
    }

    private static String packs( int count, PackType type ) {
        return count + " " + type.name().toLowerCase( Locale.ROOT ) + ( count == 1 ? "" : "s" ) ;
    }

    /** Such as '2 strips, 4 loose' or '1 bottle, 80 ml loose'. The pages do the same, in entities/form.ts. */
    public static String stock( BigDecimal amount, PackType type, BigDecimal size, Form form ) {
        BigDecimal[] parts = amount.divideAndRemainder( size ) ;
        int full = parts[ 0 ].intValue() ;
        BigDecimal loose = parts[ 1 ] ;
        if( loose.signum() == 0 ) return packs( full, type ) ;
        boolean isCounted = form == Form.TABLET || form == Form.CAPSULE ;
        String looseText = ( isCounted ? number( loose ) : amount( loose, form ) ) + " loose" ;
        return full == 0 ? looseText : packs( full, type ) + ", " + looseText ;
    }
}
