package com.sandy.aster.meds.service.stock;

import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.dao.stock.EntryKind;
import com.sandy.aster.meds.dao.stock.StockEntry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * The stock of one medicine on any day. It is calculated from the last count,
 * what came and went since, and the doses of everybody who takes it.
 * <p/>
 * The stock of a day is what is there in the morning, before its doses, with
 * everything that was entered for that day.
 */
public class Supply {

    /** Nobody plans further, and packs have changed by then. */
    private static final int HORIZON_DAYS = 400 ;

    /** One that should have come by today is expected tomorrow. */
    public record Arrival( LocalDate on, BigDecimal amount ) {}

    private final List<StockEntry> entries ;
    private final List<Regimen> regimens ;
    private final List<Arrival> arrivals ;
    private final LocalDate today ;
    private final BigDecimal left ;

    /** @param arrivals What is ordered and on its way */
    public Supply( List<StockEntry> entries, List<Regimen> regimens, List<Arrival> arrivals, LocalDate today ) {
        this.entries = entries.stream().sorted( Comparator.comparing( StockEntry::getEntryDate )
                                                          .thenComparing( StockEntry::getId ) ).toList() ;
        this.regimens = List.copyOf( regimens ) ;
        this.today = today ;
        this.arrivals = arrivals.stream()
                .map( a -> a.on().isAfter( today ) ? a : new Arrival( today.plusDays( 1 ), a.amount() ) ).toList() ;
        this.left = calculateLeft() ;
    }

    // From the last count that matters. Without one, from the first entry
    private BigDecimal calculateLeft() {
        BigDecimal stock = BigDecimal.ZERO ;
        LocalDate day = null ;
        for( StockEntry e : entries ) {
            if( e.getEntryDate().isAfter( today ) ) break ;
            if( e.getKind() == EntryKind.COUNT ) stock = e.getAmount() ;
            else {
                if( day != null ) stock = takeDoses( stock, day, e.getEntryDate() ) ;
                stock = stock.add( e.getAmount() ).max( BigDecimal.ZERO ) ;
            }
            day = e.getEntryDate() ;
        }
        return day == null ? stock : takeDoses( stock, day, today ) ;
    }

    private BigDecimal takeDoses( BigDecimal stock, LocalDate from, LocalDate until ) {
        for( LocalDate d = from; d.isBefore( until ) && stock.signum() > 0; d = d.plusDays( 1 ) ) {
            stock = stock.subtract( dosesOn( d ) ).max( BigDecimal.ZERO ) ;
        }
        return stock ;
    }

    private BigDecimal dosesOn( LocalDate day ) {
        BigDecimal sum = BigDecimal.ZERO ;
        for( Regimen r : regimens ) sum = sum.add( r.amountOn( day ) ) ;
        return sum ;
    }

    /** What is there today, before its doses. */
    public BigDecimal left() {
        return left ;
    }

    public BigDecimal onTheWay() {
        return arrivals.stream().map( Arrival::amount ).reduce( BigDecimal.ZERO, BigDecimal::add ) ;
    }

    /** All doses from the first day until before the second. */
    public BigDecimal needed( LocalDate from, LocalDate until ) {
        BigDecimal sum = BigDecimal.ZERO ;
        for( LocalDate d = from; d.isBefore( until ); d = d.plusDays( 1 ) ) sum = sum.add( dosesOn( d ) ) ;
        return sum ;
    }

    /** What will be there on a day that isn't before today, with what arrives until then. */
    public BigDecimal on( LocalDate day ) {
        BigDecimal stock = left ;
        for( LocalDate d = today; d.isBefore( day ); d = d.plusDays( 1 ) ) {
            stock = stock.subtract( dosesOn( d ) ).max( BigDecimal.ZERO ).add( arrivingOn( d.plusDays( 1 ) ) ) ;
        }
        return stock ;
    }

    /**
     * The first day with too little for all of its doses.
     *
     * @return Null if it lasts for more than a year, or nobody takes it
     */
    public LocalDate runsOut() {
        return firstShortDay( today, left, true ) ;
    }

    /** As runsOut(), but only with what is really there. */
    public LocalDate stockRunsOut() {
        return firstShortDay( today, left, false ) ;
    }

    /** When the next delivery is expected. Null if nothing is on its way. */
    public LocalDate nextArrival() {
        return arrivals.stream().map( Arrival::on ).min( Comparator.naturalOrder() ).orElse( null ) ;
    }

    /**
     * The first day with too little after the next delivery. Another result
     * than runsOut() only if there is a gap until then.
     *
     * @return Null as for runsOut(), or if nothing is on its way
     */
    public LocalDate runsOutAfterArrival() {
        LocalDate arrival = nextArrival() ;
        if( arrival == null ) return null ;
        // The delivery itself is added by firstShortDay()
        return firstShortDay( arrival, on( arrival ).subtract( arrivingOn( arrival ) ), true ) ;
    }

    /**
     * The first day with too little, if this much more is there on a day and
     * everything that is on its way. A gap before that day isn't counted.
     */
    public LocalDate lastsUntil( LocalDate from, BigDecimal more ) {
        return firstShortDay( from, on( from ).add( arrivingAfter( from ) ).add( more ), false ) ;
    }

    private LocalDate firstShortDay( LocalDate from, BigDecimal stock, boolean withArrivals ) {
        for( int i = 0; i < HORIZON_DAYS; i++ ) {
            LocalDate day = from.plusDays( i ) ;
            if( withArrivals ) stock = stock.add( arrivingOn( day ) ) ;
            BigDecimal doses = dosesOn( day ) ;
            if( doses.compareTo( stock ) > 0 ) return day ;
            stock = stock.subtract( doses ) ;
        }
        return null ;
    }

    /** What is on its way and isn't there by the end of this day. */
    public BigDecimal arrivingAfter( LocalDate day ) {
        return arrivals.stream().filter( a -> a.on().isAfter( day ) ).map( Arrival::amount )
                       .reduce( BigDecimal.ZERO, BigDecimal::add ) ;
    }

    private BigDecimal arrivingOn( LocalDate day ) {
        return arrivals.stream().filter( a -> a.on().equals( day ) ).map( Arrival::amount )
                       .reduce( BigDecimal.ZERO, BigDecimal::add ) ;
    }

    /** Whether somebody takes it, or will. */
    public boolean isInUse() {
        return regimens.stream().anyMatch( r -> r.isCurrentOrLater( today ) ) ;
    }

    /** Otherwise 0 is left only because nobody has counted yet. */
    public boolean isKnown() {
        return !entries.isEmpty() ;
    }

    /** Null if it was never counted. */
    public LocalDate lastCounted() {
        return lastOf( EntryKind.COUNT ) ;
    }

    public LocalDate lastReceived() {
        return lastOf( EntryKind.RECEIVED ) ;
    }

    private LocalDate lastOf( EntryKind kind ) {
        return entries.stream().filter( e -> e.getKind() == kind ).map( StockEntry::getEntryDate )
                      .max( Comparator.naturalOrder() ).orElse( null ) ;
    }
}
