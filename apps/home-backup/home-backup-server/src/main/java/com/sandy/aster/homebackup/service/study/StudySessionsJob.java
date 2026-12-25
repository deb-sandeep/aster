package com.sandy.aster.homebackup.service.study;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StudySessionsJob extends AsterJob {

    private final SessionImport sessions ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) throws Exception {
        SessionImport.Outcome outcome = sessions.importAll() ;
        ctx.detail( "sessions", outcome.total() ) ;
        return outcome.total() + " sessions, " + outcome.changed() + " new or changed, " +
               outcome.removed() + " removed" ;
    }
}
