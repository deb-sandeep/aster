package com.sandy.aster.core.alert;

/**
 * Reports problems to the gateway, which shows and mails them. A failed job,
 * an overdue one and a server that is down are reported without this.
 * A report that can't be written is logged, and never fails the caller.
 */
public interface Alerts {

    /** Begins an alert, or adds an occurrence to the one that lasts. */
    void raise( Alert alert ) ;

    /** The problem is over. Does nothing if there was none, so it can be called each time that all is well. */
    void resolve( String key ) ;
}
