package com.sandy.aster.sample.service.trouble;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import org.springframework.stereotype.Component;

/** Takes a while, to see what happens to a running job when the server stops. */
@Component
public class SlowJob extends AsterJob {

    @Override
    public String executeJob( JobContext ctx, JobState state ) throws InterruptedException {
        int seconds = Integer.parseInt( ctx.requireData( "seconds" ) ) ;
        Thread.sleep( seconds * 1000L ) ;
        return "Took " + seconds + " seconds" ;
    }
}
