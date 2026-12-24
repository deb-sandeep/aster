package com.sandy.aster.core.job.internal;

import org.springframework.data.repository.CrudRepository;

import java.util.Optional;

public interface JobStateRepo extends CrudRepository<JobStateEntity, Integer> {
    Optional<JobStateEntity> findByJobName( String jobName ) ;
}
