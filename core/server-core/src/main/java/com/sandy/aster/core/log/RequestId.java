package com.sandy.aster.core.log;

import org.slf4j.MDC;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Identifies one request, or one job run, on every log line it writes. The
 * gateway passes it on, so one ID finds the lines on both sides.
 */
public final class RequestId {

    public static final String HEADER = "X-Aster-Request-Id" ;
    public static final String MDC_KEY = "requestId" ;

    // Restricted, since the value goes into the log and the database
    private static final Pattern VALID = Pattern.compile( "[A-Za-z0-9-]{1,32}" ) ;

    private RequestId() {}

    /** Null outside a request or job run. */
    public static String current() {
        return MDC.get( MDC_KEY ) ;
    }

    public static String create() {
        return UUID.randomUUID().toString().replace( "-", "" ).substring( 0, 12 ) ;
    }

    public static boolean isValid( String id ) {
        return id != null && VALID.matcher( id ).matches() ;
    }
}
