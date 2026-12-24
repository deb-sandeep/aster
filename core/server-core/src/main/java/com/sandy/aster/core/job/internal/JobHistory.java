package com.sandy.aster.core.job.internal;

import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.job.JobRunVO;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Searches and cleans up past runs. */
@RequiredArgsConstructor
public class JobHistory {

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

    private final JobRunRepo repo ;

    JobRunVO get( long id ) {
        return repo.findById( id ).map( JobRun::toVO )
                   .orElseThrow( () -> new NotFoundException( "Run " + id + " not found" ) ) ;
    }

    RunPage search( RunFilter filter, int page, int size ) {
        Page<JobRun> found = repo.findAll( matching( filter ), PageRequest.of(
                Math.max( page, 0 ), Math.clamp( size, 1, MAX_PAGE_SIZE ),
                Sort.Direction.DESC, "id" ) ) ;
        return new RunPage( found.map( JobRun::toVO ).getContent(), found.getNumber(),
                            found.getTotalPages(), found.getTotalElements() ) ;
    }

    /** Leaves runs in progress alone. Returns how many were deleted. */
    int delete( RunFilter filter ) {
        List<Long> ids = repo.findAll( matching( filter ) ).stream()
                .filter( r -> !JobRun.RUNNING.equals( r.getResult() ) )
                .map( JobRun::getId ).toList() ;
        repo.deleteAllByIdInBatch( ids ) ;
        return ids.size() ;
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
