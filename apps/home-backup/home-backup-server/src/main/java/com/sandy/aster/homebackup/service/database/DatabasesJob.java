package com.sandy.aster.homebackup.service.database;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import com.sandy.aster.homebackup.dao.result.BackupResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class DatabasesJob extends AsterJob {

    private static final DayOfWeek CHECK_DAY = DayOfWeek.SUNDAY ;

    private final DatabaseProperties props ;
    private final DatabaseBackup backup ;
    private final DatabaseService databases ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) throws Exception {
        if( !props.isConfigured() ) {
            throw new IllegalStateException( "Set home-backup.database in the external configuration" ) ;
        }
        List<BackupResult> all ;
        try {
            all = backup.backUpAll() ;
        }
        finally {
            databases.forgetRestorePoints() ;
        }
        List<BackupResult> failed = all.stream().filter( r -> !r.isSuccess() ).toList() ;
        ctx.detail( "databases", all.size() ) ;
        ctx.detail( "failed", failed.size() ) ;

        // After a failure, everything stays that could still be needed
        if( !failed.isEmpty() ) {
            throw new IllegalStateException( failed.stream()
                    .map( r -> r.getItem() + ": " + r.getMessage() )
                    .collect( Collectors.joining( "\n" ) ) ) ;
        }
        backup.removeOldRestorePoints() ;
        databases.forgetRestorePoints() ;

        boolean check = LocalDate.now().getDayOfWeek() == CHECK_DAY ;
        if( check ) backup.checkRepository() ;
        return all.size() + " databases backed up" + ( check ? ", repository checked" : "" ) ;
    }
}
