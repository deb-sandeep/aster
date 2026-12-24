package com.sandy.aster.core.job.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface JobRunRepo extends JpaRepository<JobRun, Long>, JpaSpecificationExecutor<JobRun> {

    Optional<JobRun> findFirstByJobNameOrderByIdDesc( String jobName ) ;

    /** At startup nothing can be running, so these were cut off. */
    @Modifying
    @Query( """
            UPDATE JobRun r SET r.result = 'FAILURE', r.remarks = 'Interrupted by a restart'
            WHERE r.result = 'RUNNING'
            """ )
    int failInterrupted() ;

    @Query( "SELECT r.id FROM JobRun r WHERE r.startedAt < :before AND r.result <> 'RUNNING'" )
    List<Long> findOld( @Param( "before" ) Instant before ) ;
}
