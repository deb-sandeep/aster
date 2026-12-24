package com.sandy.aster.core.job.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table( name = "core_job" )
public class JobStateEntity {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Integer id ;

    private String jobName ;

    @Column( columnDefinition = "LONGTEXT" )
    private String state ;

    private Instant updatedAt ;
}
