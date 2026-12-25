package com.sandy.aster.homebackup.service.database;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import com.sandy.aster.homebackup.dao.result.BackupResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class RestoreTestJob extends AsterJob {

    private final RestoreTest restoreTest ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) throws Exception {
        List<BackupResult> all = restoreTest.testAll() ;
        String summary = all.stream().map( r -> r.getItem() + ": " + r.getMessage() )
                            .collect( Collectors.joining( "\n" ) ) ;
        if( all.stream().anyMatch( r -> !r.isSuccess() ) ) throw new IllegalStateException( summary ) ;
        return all.size() + " databases restored\n" + summary ;
    }
}
