package com.sandy.aster.aihub.service.limit;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Keeps to requests per minute and per UTC day, as providers count them.
 * Requests are spread evenly over the minute. Not thread-safe.
 */
public final class RateWindow {

    private static final long MINUTE = 60_000 ;
    private static final long DAY = 24 * 60 * MINUTE ;
    // A little slower than allowed, since the provider's minute isn't ours
    private static final double MARGIN = 1.05 ;

    private final Deque<Long> lastMinute = new ArrayDeque<>() ;
    private long day ;
    private int today ;

    /** @param today What was sent today before the hub started */
    public RateWindow( long now, int today ) {
        this.day = now / DAY ;
        this.today = today ;
    }

    public void record( long now ) {
        roll( now ) ;
        lastMinute.addLast( now ) ;
        today++ ;
    }

    /** When the next request may go, without regard to the limit for the day. */
    public long nextAt( long now, int rpm ) {
        roll( now ) ;
        if( rpm == 0 || lastMinute.isEmpty() ) return now ;
        long next = lastMinute.peekLast() + Math.round( MINUTE * MARGIN / rpm ) ;
        if( lastMinute.size() >= rpm ) next = Math.max( next, lastMinute.peekFirst() + MINUTE ) ;
        return Math.max( now, next ) ;
    }

    public boolean isDayUsedUp( long now, int rpd ) {
        roll( now ) ;
        return rpd > 0 && today >= rpd ;
    }

    public int today( long now ) {
        roll( now ) ;
        return today ;
    }

    public int inLastMinute( long now ) {
        roll( now ) ;
        return lastMinute.size() ;
    }

    public static long nextDay( long now ) { return ( now / DAY + 1 ) * DAY ; }

    private void roll( long now ) {
        while( !lastMinute.isEmpty() && lastMinute.peekFirst() <= now - MINUTE ) lastMinute.removeFirst() ;
        if( now / DAY != day ) {
            day = now / DAY ;
            today = 0 ;
        }
    }
}
