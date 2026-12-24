package com.sandy.aster.core.job;

import java.time.Instant;

/**
 * @param endedAt    Null while running, or if the server stopped during the run
 * @param stackTrace Null unless the run failed with an exception
 */
public record JobRunVO( long id, String jobName, String trigger, String triggeredBy,
                        Instant startedAt, Instant endedAt, String result,
                        String remarks, String stackTrace, String requestId ) {}
