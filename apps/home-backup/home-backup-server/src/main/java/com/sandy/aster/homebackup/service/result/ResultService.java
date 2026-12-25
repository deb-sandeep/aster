package com.sandy.aster.homebackup.service.result;

import com.sandy.aster.homebackup.dao.result.BackupResult;
import com.sandy.aster.homebackup.dao.result.repo.BackupResultRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/** The record of what was backed up. All kinds of backup share it. */
@Service
@RequiredArgsConstructor
public class ResultService {

    private static final int MAX_MESSAGE = 1024 ;

    private final BackupResultRepo repo ;

    /** One run, with a result for each item. */
    public record Run( Instant startedAt, List<BackupResult> results ) {

        public Instant endedAt() {
            return results.stream().map( BackupResult::getEndedAt ).max( Comparator.naturalOrder() ).orElseThrow() ;
        }

        public boolean isSuccess() {
            return results.stream().allMatch( BackupResult::isSuccess ) ;
        }

        /** Null if it isn't known of any item. */
        public Long bytes() {
            return results.stream().map( BackupResult::getBytes ).filter( Objects::nonNull )
                          .reduce( Long::sum ).orElse( null ) ;
        }
    }

    /** @param runStartedAt The same for every item of a run */
    public static BackupResult begin( String kind, String item, Instant runStartedAt ) {
        BackupResult result = new BackupResult() ;
        result.setRunStartedAt( runStartedAt ) ;
        result.setKind( kind ) ;
        result.setItem( item ) ;
        result.setStartedAt( Instant.now() ) ;
        return result ;
    }

    /** @param message Can be null */
    @Transactional
    public BackupResult end( BackupResult result, boolean success, String message ) {
        result.setEndedAt( Instant.now() ) ;
        result.setSuccess( success ) ;
        result.setMessage( message == null || message.length() <= MAX_MESSAGE
                           ? message : message.substring( 0, MAX_MESSAGE ) ) ;
        return repo.save( result ) ;
    }

    public List<BackupResult> newest( String kind, int count ) {
        return repo.findByKindOrderByIdDesc( kind, Limit.of( count ) ) ;
    }

    /** Newest first. */
    public List<Run> newestRuns( String kind, int count ) {
        return getRuns( kind, newestRunStarts( kind, count ) ) ;
    }

    /** Newest first. */
    public List<Instant> newestRunStarts( String kind, int count ) {
        return repo.findRuns( kind, Limit.of( count ) ) ;
    }

    /** In the order of the start times. */
    public List<Run> getRuns( String kind, List<Instant> starts ) {
        if( starts.isEmpty() ) return List.of() ;

        Map<Instant, List<BackupResult>> byStart =
                repo.findByKindAndRunStartedAtInOrderByItem( kind, starts ).stream()
                    .collect( Collectors.groupingBy( BackupResult::getRunStartedAt ) ) ;
        return starts.stream().map( start -> new Run( start, byStart.get( start ) ) ).toList() ;
    }

    public Optional<BackupResult> last( String kind, String item ) {
        return repo.findFirstByKindAndItemOrderByIdDesc( kind, item ) ;
    }

    public Optional<BackupResult> lastSuccess( String kind, String item ) {
        return repo.findFirstByKindAndItemAndSuccessTrueOrderByIdDesc( kind, item ) ;
    }

    public Optional<BackupResult> ofSnapshot( String snapshotId ) {
        return repo.findFirstBySnapshotId( snapshotId ) ;
    }
}
