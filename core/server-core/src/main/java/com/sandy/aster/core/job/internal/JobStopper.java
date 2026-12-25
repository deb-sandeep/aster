package com.sandy.aster.core.job.internal;

import lombok.RequiredArgsConstructor;
import org.springframework.context.SmartLifecycle;

/**
 * Lets running jobs end when the server stops. Not part of the runner: that
 * one uses the scheduler, and Spring doesn't wait for a bean that it stops
 * because of another one.
 */
@RequiredArgsConstructor
public class JobStopper implements SmartLifecycle {

    private final JobRunner runner ;
    private volatile boolean started = false ;

    @Override
    public void start() {
        started = true ;
    }

    @Override
    public boolean isRunning() {
        return started ;
    }

    /** Together with the web server and the scheduler, which start nothing new from then on. */
    @Override
    public int getPhase() {
        return SmartLifecycle.DEFAULT_PHASE - 1024 ;
    }

    @Override
    public void stop() {
        started = false ;
        runner.stopJobs() ;
    }

    @Override
    public void stop( Runnable callback ) {
        // On a thread of its own, so that requests and jobs get the same seconds
        Thread.ofPlatform().name( "stop-jobs" ).start( () -> {
            try {
                stop() ;
            }
            finally {
                callback.run() ;
            }
        } ) ;
    }
}
