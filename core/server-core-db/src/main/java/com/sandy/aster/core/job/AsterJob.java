package com.sandy.aster.core.job;

/**
 * A task that runs on a schedule, or when asked. Make it a Spring bean, and
 * set it up under aster.jobs in the configuration. One class can be set up
 * several times, with different data.
 * <p/>
 * The bean is shared by all its runs, so keep what belongs to one run in
 * local variables, not in fields.
 */
public abstract class AsterJob {

    protected void preExecute( JobContext ctx, JobState state ) throws Exception {
        // Default no-op
    }

    /**
     * @return Remarks for the run's history, e.g. what was done. Returning
     *         means the job succeeded. A failure must be thrown, so don't
     *         swallow exceptions.
     */
    public abstract String executeJob( JobContext ctx, JobState state ) throws Exception ;

    /** Called only if executeJob succeeded. Throwing here fails the run. */
    protected void postExecute( JobContext ctx, JobState state ) throws Exception {
        // Default no-op
    }

    // Lets the runner, in another package, call the hooks
    public final String run( JobContext ctx, JobState state ) throws Exception {
        preExecute( ctx, state ) ;
        String remarks = executeJob( ctx, state ) ;
        postExecute( ctx, state ) ;
        return remarks ;
    }
}
