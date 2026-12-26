package com.sandy.aster.gateway.dao.alert;

/** The least first. */
public enum Severity {
    INFO, WARNING, ERROR, CRITICAL ;

    /** Whether somebody should hear of it at once. */
    public boolean isUrgent() {
        return compareTo( ERROR ) >= 0 ;
    }
}
