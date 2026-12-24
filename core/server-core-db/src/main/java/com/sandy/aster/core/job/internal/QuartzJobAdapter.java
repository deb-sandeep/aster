package com.sandy.aster.core.job.internal;

import lombok.RequiredArgsConstructor;
import org.quartz.Job;
import org.quartz.JobExecutionContext;

/** Hands every run over from Quartz to the runner. */
@RequiredArgsConstructor
public class QuartzJobAdapter implements Job {

    // Set only for a manual run, which has already begun
    static final String RUN_ID = "runId" ;

    private final JobRunner runner ;

    @Override
    public void execute( JobExecutionContext context ) {
        String job = context.getJobDetail().getKey().getName() ;
        if( context.getMergedJobDataMap().containsKey( RUN_ID ) ) {
            runner.execute( job, context.getMergedJobDataMap().getLong( RUN_ID ) ) ;
        }
        else {
            runner.runScheduled( job ) ;
        }
    }
}
