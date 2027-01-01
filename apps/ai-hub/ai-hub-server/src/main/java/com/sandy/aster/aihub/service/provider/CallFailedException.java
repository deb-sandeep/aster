package com.sandy.aster.aihub.service.provider;

import com.sandy.aster.aihub.service.routing.FailureKind;
import lombok.Getter;

import java.time.Duration;

/** A model gave no usable answer. */
@Getter
public class CallFailedException extends Exception {

    /** What has to wait. */
    public enum Scope {
        MODEL,
        /** All models of the same tier, since limits of free models don't hold for paid ones. */
        TIER,
        TIER_FOR_THE_DAY,
        GATEWAY
    }

    private final FailureKind kind ;
    // Null unless something has to wait
    private final Scope scope ;
    // Null if the provider didn't say
    private final transient Duration retryAfter ;
    // Tokens can have been used all the same. Null if not known
    private final transient Answer.Usage usage ;
    // The key is wrong or the credit is gone, so an operator has to do something
    private final boolean needsOperator ;

    private CallFailedException( FailureKind kind, String reason, Scope scope, Duration retryAfter, Answer.Usage usage,
                                 boolean needsOperator ) {
        super( reason ) ;
        this.kind = kind ;
        this.scope = scope ;
        this.retryAfter = retryAfter ;
        this.usage = usage ;
        this.needsOperator = needsOperator ;
    }

    static CallFailedException of( FailureKind kind, String reason ) {
        return new CallFailedException( kind, reason, null, null, null, false ) ;
    }

    static CallFailedException of( FailureKind kind, String reason, Answer.Usage usage ) {
        return new CallFailedException( kind, reason, null, null, usage, false ) ;
    }

    static CallFailedException rateLimit( Scope scope, String reason, Duration retryAfter ) {
        FailureKind kind = scope == Scope.TIER_FOR_THE_DAY ? FailureKind.RATE_LIMITED_RPD : FailureKind.RATE_LIMITED_RPM ;
        return new CallFailedException( kind, reason, scope, retryAfter, null, false ) ;
    }

    static CallFailedException forOperator( Scope scope, String reason ) {
        return new CallFailedException( FailureKind.OTHER, reason, scope, null, null, true ) ;
    }
}
