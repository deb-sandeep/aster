package com.sandy.aster.homebackup.dao.result.repo;

import com.sandy.aster.homebackup.dao.result.BackupResult;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BackupResultRepo extends JpaRepository<BackupResult, Long> {

    List<BackupResult> findByKindOrderByIdDesc( String kind, Limit limit ) ;

    Optional<BackupResult> findFirstByKindAndItemOrderByIdDesc( String kind, String item ) ;

    Optional<BackupResult> findFirstByKindAndItemAndSuccessTrueOrderByIdDesc( String kind, String item ) ;

    Optional<BackupResult> findFirstBySnapshotId( String snapshotId ) ;
}
