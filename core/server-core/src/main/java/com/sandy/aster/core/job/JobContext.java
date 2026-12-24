package com.sandy.aster.core.job;

import java.time.Instant;

/** What a job can know about, and do with, its current run. */
public interface JobContext {

    String jobName() ;

    Instant startedAt() ;

    boolean isManual() ;

    /** A value from the job's data in the configuration. Null if absent. */
    String data( String key ) ;

    /** As data(), but fails the run with a clear message if absent. */
    String requireData( String key ) ;

    /** Adds to the detail part of the job's status file. */
    void detail( String key, Object value ) ;

    /**
     * Saves the state now, so that it survives even if the run fails later.
     * For jobs that finish their work in steps, such as one day at a time.
     */
    void checkpoint() ;
}
