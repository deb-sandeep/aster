package com.sandy.aster.homebackup.service.overview;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import com.sandy.aster.homebackup.service.overview.KindStatus.State;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Fails if a backup is too old. A run that was missed while the server was down
 * isn't caught up, and nothing else would tell.
 */
@Component
@RequiredArgsConstructor
public class FreshnessJob extends AsterJob {

    private final List<BackupKind> kinds ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) {
        List<String> old = new ArrayList<>() ;
        int checked = 0 ;
        for( BackupKind kind : kinds ) {
            KindStatus status = kind.status() ;
            if( status.state() == State.NOT_CONFIGURED ) continue ;
            checked++ ;
            if( status.state() == State.STALE || status.state() == State.NEVER ) {
                old.add( kind.displayName() + ": " + status.headline() ) ;
            }
        }
        if( !old.isEmpty() ) throw new IllegalStateException( String.join( ". ", old ) ) ;
        return checked == 0 ? "No backup is set up" : "All backups are recent" ;
    }
}
