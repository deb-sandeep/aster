package com.sandy.aster.homebackup.service.screenshot;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ScreenshotsJob extends AsterJob {

    private final ScreenshotProperties props ;
    private final ScreenshotPull pull ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) throws Exception {
        if( !props.isConfigured() || props.sshHost() == null || props.sourceFolder() == null ) {
            throw new IllegalStateException( "Set archive, ssh-host and source-folder of " +
                                             "home-backup.screenshots in the external configuration" ) ;
        }
        int count = pull.pull() ;
        ctx.detail( "files", count ) ;
        return count == 0 ? "Nothing new" : count + ( count == 1 ? " image" : " images" ) + " filed" ;
    }
}
