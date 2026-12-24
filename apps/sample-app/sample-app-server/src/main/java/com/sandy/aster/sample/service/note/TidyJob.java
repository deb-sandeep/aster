package com.sandy.aster.sample.service.note;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/** Deletes notes that were finished some time ago. */
@Component
@RequiredArgsConstructor
public class TidyJob extends AsterJob {

    private final NoteService noteService ;

    // About the job, not one run, so it can be a field
    private final AtomicBoolean failNext = new AtomicBoolean() ;

    /** Makes the next run fail, to see how a failure is shown. */
    public void failNext() {
        failNext.set( true ) ;
    }

    @Override
    public String executeJob( JobContext ctx, JobState state ) {
        if( failNext.getAndSet( false ) ) {
            throw new IllegalStateException( "Failed because an operator asked for it" ) ;
        }
        int count = noteService.deleteOldNotes() ;
        ctx.detail( "deleted", count ) ;
        return count + ( count == 1 ? " note deleted" : " notes deleted" ) ;
    }
}
