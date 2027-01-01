package com.sandy.aster.core.job.internal;

import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.db.ListConditions;
import com.sandy.aster.core.job.JobRunVO;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.List;

/** Searches and cleans up past runs. */
@RequiredArgsConstructor
public class JobHistory {

    public record RunPage( List<JobRunVO> runs, int page, int totalPages, long totalRuns ) {}

    /**
     * What to search the history for. All parts are optional.
     *
     * @param job       Job names. One that starts with '~' matches any job whose
     *                  name contains the rest.
     * @param from      Started at or after this time
     * @param to        Started before this time
     * @param startedBy Part of the login name, or of "Schedule"
     * @param remarks   Part of the remarks
     */
    public record RunFilter( List<Long> id, List<String> job, List<String> result,
                             Instant from, Instant to, String startedBy, String remarks,
                             Double minMillis, Double maxMillis ) {}

    /** What the history can be sorted by. */
    public enum RunSort { RESULT, STARTED, JOB, DURATION, STARTED_BY, REMARKS }

    private static final int MAX_PAGE_SIZE = 500 ;

    private final JobRunRepo repo ;

    JobRunVO get( long id ) {
        return repo.findById( id ).map( JobRun::toVO )
                   .orElseThrow( () -> new NotFoundException( "Run " + id + " not found" ) ) ;
    }

    /** @param sort The newest first if it is null */
    RunPage search( RunFilter filter, RunSort sort, boolean descending, int page, int size ) {
        Page<JobRun> found = repo.findAll( matching( filter, sort, descending ), PageRequest.of(
                Math.max( page, 0 ), Math.clamp( size, 1, MAX_PAGE_SIZE ) ) ) ;
        return new RunPage( found.map( JobRun::toVO ).getContent(), found.getNumber(),
                            found.getTotalPages(), found.getTotalElements() ) ;
    }

    /** Leaves runs in progress alone. Returns how many were deleted. */
    int delete( RunFilter filter ) {
        List<Long> ids = repo.findAll( matching( filter, null, false ) ).stream()
                .filter( r -> !JobRun.RUNNING.equals( r.getResult() ) )
                .map( JobRun::getId ).toList() ;
        repo.deleteAllByIdInBatch( ids ) ;
        return ids.size() ;
    }

    private Specification<JobRun> matching( RunFilter f, RunSort sort, boolean descending ) {
        return ( run, query, cb ) -> {
            Expression<String> startedBy = cb.<String>selectCase()
                    .when( cb.equal( run.get( "triggerType" ), JobRun.MANUAL ), run.<String>get( "triggeredBy" ) )
                    .otherwise( "Schedule" ) ;
            ListConditions conditions = new ListConditions( cb )
                    .oneOf( run.get( "id" ), f.id() )
                    .oneOf( run.get( "result" ), f.result() )
                    .atLeast( run.<Instant>get( "startedAt" ), f.from() )
                    .before( run.<Instant>get( "startedAt" ), f.to() )
                    .contains( startedBy, f.startedBy() )
                    .contains( run.get( "remarks" ), f.remarks() )
                    .atLeast( run.<Double>get( "tookMillis" ), f.minMillis() )
                    .atMost( run.<Double>get( "tookMillis" ), f.maxMillis() ) ;
            conditions.sort( query, sort == null ? null : switch( sort ) {
                case RESULT     -> run.get( "result" ) ;
                case STARTED    -> run.get( "startedAt" ) ;
                case JOB        -> run.get( "jobName" ) ;
                case DURATION   -> run.get( "tookMillis" ) ;
                case STARTED_BY -> startedBy ;
                case REMARKS    -> run.get( "remarks" ) ;
            }, descending, run.get( "id" ) ) ;
            if( f.job() == null || f.job().isEmpty() ) return conditions.toPredicate() ;
            return cb.and( conditions.toPredicate(), cb.or( f.job().stream().map( j -> j.startsWith( "~" )
                    ? cb.gt( cb.locate( run.get( "jobName" ), j.substring( 1 ).toLowerCase() ), 0 )
                    : cb.equal( run.get( "jobName" ), j ) ).toArray( Predicate[]::new ) ) ) ;
        } ;
    }
}
