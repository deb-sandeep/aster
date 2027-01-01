package com.sandy.aster.aihub.service.audit;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Notes the sizes of the day for the forecast, and compares the database with the files. */
@Component
@RequiredArgsConstructor
public class StorageJob extends AsterJob {

    private final StorageService storage ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) throws Exception {
        storage.sample() ;
        long difference = storage.difference() ;
        return difference == 0 ? "Files and database agree" : "On the disk are " + difference + " bytes more than the database knows" ;
    }
}
