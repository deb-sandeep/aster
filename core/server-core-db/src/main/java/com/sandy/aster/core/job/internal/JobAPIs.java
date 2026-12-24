package com.sandy.aster.core.job.internal;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.job.JobInfo;
import com.sandy.aster.core.job.JobManager;
import com.sandy.aster.core.job.JobRunVO;
import com.sandy.aster.core.security.CurrentUser;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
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

    public record RunPage( List<JobRunVO> runs, int page, int totalPages, long totalRuns ) {}

    /**
     * What to search the history for. All parts are optional.
     *
     * @param job  Job names. One that starts with '~' matches any job whose
     *             name contains the rest.
     * @param from Started at or after this time
     * @param to   Started before this time
     */
    public record RunFilter( List<Long> id, List<String> job, String result,
                             Instant from, Instant to ) {}

    private static final int MAX_PAGE_SIZE = 500 ;

    private final JobManager manager ;
    private final JobRunRepo repo ;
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
        return AR.success( repo.findById( id ).map( JobRun::toVO )
                .orElseThrow( () -> new NotFoundException( "Run " + id + " not found" ) ) ) ;
    }

    @GetMapping( "/Run" )
    public ResponseEntity<AR<RunPage>> searchRuns( RunFilter filter,
                                                   @RequestParam( defaultValue = "0" ) int page,
                                                   @RequestParam( defaultValue = "50" ) int size ) {
        currentUser.requireLogin() ;
        Page<JobRun> found = repo.findAll( matching( filter ), PageRequest.of(
                Math.max( page, 0 ), Math.clamp( size, 1, MAX_PAGE_SIZE ),
                Sort.Direction.DESC, "id" ) ) ;
        return AR.success( new RunPage( found.map( JobRun::toVO ).getContent(), found.getNumber(),
                                        found.getTotalPages(), found.getTotalElements() ) ) ;
    }

    /** Deletes every matching run that has finished, and returns how many. */
    @DeleteMapping( "/Run" )
    public ResponseEntity<AR<Integer>> deleteRuns( RunFilter filter ) {
        String user = currentUser.requireLogin().loginName() ;
        List<Long> ids = repo.findAll( matching( filter ) ).stream()
                .filter( r -> !JobRun.RUNNING.equals( r.getResult() ) )
                .map( JobRun::getId ).toList() ;
        repo.deleteAllByIdInBatch( ids ) ;
        log.info( "{} job runs deleted by {}", ids.size(), user ) ;
        return AR.success( ids.size() ) ;
    }

    private Specification<JobRun> matching( RunFilter f ) {
        return ( run, query, cb ) -> {
            List<Predicate> all = new ArrayList<>() ;
            if( f.id() != null && !f.id().isEmpty() ) {
                all.add( run.get( "id" ).in( f.id() ) ) ;
            }
            if( f.job() != null && !f.job().isEmpty() ) {
                all.add( cb.or( f.job().stream().map( j -> j.startsWith( "~" )
                        ? cb.gt( cb.locate( run.get( "jobName" ), j.substring( 1 ).toLowerCase() ), 0 )
                        : cb.equal( run.get( "jobName" ), j ) ).toArray( Predicate[]::new ) ) ) ;
            }
            if( f.result() != null && !f.result().isBlank() ) {
                all.add( cb.equal( run.get( "result" ), f.result() ) ) ;
            }
            if( f.from() != null ) {
                all.add( cb.greaterThanOrEqualTo( run.get( "startedAt" ), f.from() ) ) ;
            }
            if( f.to() != null ) {
                all.add( cb.lessThan( run.get( "startedAt" ), f.to() ) ) ;
            }
            return cb.and( all.toArray( Predicate[]::new ) ) ;
        } ;
    }
}
