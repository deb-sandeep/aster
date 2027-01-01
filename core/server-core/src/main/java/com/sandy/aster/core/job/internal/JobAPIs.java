package com.sandy.aster.core.job.internal;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.job.JobInfo;
import com.sandy.aster.core.job.JobManager;
import com.sandy.aster.core.job.JobRunVO;
import com.sandy.aster.core.job.internal.JobHistory.RunFilter;
import com.sandy.aster.core.job.internal.JobHistory.RunPage;
import com.sandy.aster.core.job.internal.JobHistory.RunSort;
import com.sandy.aster.core.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Jobs and their history. Always needs a login, since the history can hold
 * stack traces.
 */
@Slf4j
@RestController
@RequestMapping( "/Job" )
@RequiredArgsConstructor
public class JobAPIs {

    private final JobManager manager ;
    private final JobHistory history ;
    private final CurrentUser currentUser ;

    @GetMapping
    public ResponseEntity<AR<List<JobInfo>>> getJobs() {
        currentUser.requireLogin() ;
        return AR.success( manager.getJobs() ) ;
    }

    /** Returns the run's ID at once. Fetch the run to see when it is done. */
    @PostMapping( "/{name}/Run" )
    public ResponseEntity<AR<Long>> runNow( @PathVariable String name ) {
        return AR.success( manager.runNow( name, currentUser.requireLogin().loginName() ) ) ;
    }

    @GetMapping( "/Run/{id}" )
    public ResponseEntity<AR<JobRunVO>> getRun( @PathVariable long id ) {
        currentUser.requireLogin() ;
        return AR.success( history.get( id ) ) ;
    }

    @GetMapping( "/Run" )
    public ResponseEntity<AR<RunPage>> searchRuns( RunFilter filter,
                                                   @RequestParam( required = false ) RunSort sort,
                                                   @RequestParam( defaultValue = "false" ) boolean descending,
                                                   @RequestParam( defaultValue = "0" ) int page,
                                                   @RequestParam( defaultValue = "50" ) int size ) {
        currentUser.requireLogin() ;
        return AR.success( history.search( filter, sort, descending, page, size ) ) ;
    }

    /** Deletes every matching run that has finished, and returns how many. */
    @DeleteMapping( "/Run" )
    public ResponseEntity<AR<Integer>> deleteRuns( RunFilter filter ) {
        String user = currentUser.requireLogin().loginName() ;
        int count = history.delete( filter ) ;
        log.info( "{} job runs deleted by {}", count, user ) ;
        return AR.success( count ) ;
    }
}
