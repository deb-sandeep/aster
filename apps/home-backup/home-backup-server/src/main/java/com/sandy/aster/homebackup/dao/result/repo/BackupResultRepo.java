package com.sandy.aster.homebackup.dao.result.repo;

import com.sandy.aster.homebackup.dao.result.BackupResult;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BackupResultRepo extends JpaRepository<BackupResult, Long> {

    List<BackupResult> findByKindOrderByIdDesc( String kind, Limit limit ) ;

    /** When the newest runs started, newest first. */
    @Query( "SELECT DISTINCT r.runStartedAt FROM BackupResult r " +
            "WHERE r.kind = :kind AND r.runStartedAt IS NOT NULL ORDER BY r.runStartedAt DESC" )
    List<Instant> findRuns( String kind, Limit limit ) ;

    List<BackupResult> findByKindAndRunStartedAtInOrderByItem( String kind, Collection<Instant> runs ) ;

    Optional<BackupResult> findFirstByKindAndItemOrderByIdDesc( String kind, String item ) ;

    Optional<BackupResult> findFirstByKindAndItemAndSuccessTrueOrderByIdDesc( String kind, String item ) ;

    Optional<BackupResult> findFirstBySnapshotId( String snapshotId ) ;
}
