package com.sandy.aster.aihub.service.routing;

import java.util.Arrays;
import java.util.Optional;

/** Why an attempt failed, or why a model is held back. Each has its own list of fallbacks. */
public enum FailureKind {

    RATE_LIMITED_RPM( "rateLimitedRPM" ),
    RATE_LIMITED_RPD( "rateLimitedRPD" ),
    UNREACHABLE( "unreachable" ),
    SERVER_ERROR( "serverError" ),
    TIMEOUT( "timeout" ),
    BAD_REPLY( "badReply" ),
    TRUNCATED( "truncated" ),
    /** Never the failure of an attempt: the application's money is spent. */
    BUDGET( "budget" ),
    /** Never the failure of an attempt: an operator has set it. */
    PASSTHROUGH( "passthrough" ),
    OTHER( null ) ;

    public static final String DEFAULT_GUARD = "default" ;

    private final String guard ;

    FailureKind( String guard ) { this.guard = guard ; }

    /** Its name in a configuration. Null for OTHER, which follows the default. */
    public String guard() { return guard ; }

    /** Not the fault of the request, so it costs no retry. */
    public boolean isHandedBack() {
        return this == RATE_LIMITED_RPM || this == RATE_LIMITED_RPD || this == UNREACHABLE ;
    }

    public static Optional<FailureKind> ofGuard( String guard ) {
        return Arrays.stream( values() ).filter( k -> k.guard != null && k.guard.equals( guard ) ).findFirst() ;
    }
}
