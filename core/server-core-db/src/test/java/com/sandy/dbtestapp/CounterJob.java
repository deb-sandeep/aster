package com.sandy.dbtestapp;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import org.springframework.stereotype.Component;

import java.util.concurrent.CountDownLatch;

/** Counts its runs in its state, then ends the way its data says. */
@Component
public class CounterJob extends AsterJob {

    static volatile CountDownLatch gate = new CountDownLatch( 0 ) ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) throws Exception {
        Integer before = state.getInteger( "count" ) ;
        int count = before == null ? 1 : before + 1 ;
        state.set( "count", count ) ;
        ctx.detail( "count", count ) ;

        switch( ctx.requireData( "end" ) ) {
            case "wait"  -> gate.await() ;
            case "throw" -> throw new IllegalStateException( "no luck" ) ;
            case "error" -> throw new StackOverflowError() ;
            case "checkpoint" -> {
                ctx.checkpoint() ;
                state.set( "count", 100 ) ;
                throw new IllegalStateException( "after checkpoint" ) ;
            }
            default -> {}
        }
        return "Run " + count + "\nsecond line" ;
    }
}
