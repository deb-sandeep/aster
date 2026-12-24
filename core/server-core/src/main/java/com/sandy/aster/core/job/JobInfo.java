package com.sandy.aster.core.job;

import java.time.Instant;

/**
 * @param schedule Null for a job that only runs when asked
 * @param nextRun  Null if the job is inactive or has no schedule
 * @param lastRun  Null if the job has never run
 */
public record JobInfo( String name, String description, boolean active, String schedule,
                       Instant nextRun, JobRunVO lastRun ) {}
