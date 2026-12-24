package com.sandy.aster.core.job;

import java.util.List;

public interface JobManager {

    List<JobInfo> getJobs() ;

    /**
     * Starts a run and returns without waiting for it to finish.
     *
     * @param user Who asked for it, for the history. Can be null.
     * @return The ID of the run
     * @throws com.sandy.aster.core.api.NotFoundException if there is no such job
     * @throws com.sandy.aster.core.api.ConflictException if it is inactive,
     *         or already running
     */
    long runNow( String jobName, String user ) ;
}
