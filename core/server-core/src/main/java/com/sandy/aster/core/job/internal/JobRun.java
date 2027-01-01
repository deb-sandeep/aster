package com.sandy.aster.core.job.internal;

import com.sandy.aster.core.job.JobRunVO;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Formula;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table( name = "core_job_run" )
public class JobRun {

    static final String RUNNING = "RUNNING" ;
    static final String SUCCESS = "SUCCESS" ;
    static final String FAILURE = "FAILURE" ;

    static final String SCHEDULE = "SCHEDULE" ;
    static final String MANUAL   = "MANUAL" ;

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String jobName ;
    private String triggerType ;
    private String triggeredBy ;
    private Instant startedAt ;
    private Instant endedAt ;
    private String result ;

    @Column( columnDefinition = "TEXT" )
    private String remarks ;

    @Column( columnDefinition = "MEDIUMTEXT" )
    private String stackTrace ;

    private String requestId ;

    // To sort and filter by. Null while it is running
    @Formula( "( unix_timestamp( ended_at ) - unix_timestamp( started_at ) ) * 1000" )
    private Double tookMillis ;

    JobRunVO toVO() {
        return new JobRunVO( id, jobName, triggerType, triggeredBy, startedAt, endedAt,
                             result, remarks, stackTrace, requestId ) ;
    }
}
