package com.sandy.aster.homebackup.dao.result;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;

/** What one run did for one item, such as a database. */
@Data
@Entity
@Table( name = "backup_result" )
public class BackupResult {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String kind ;
    // The same for all results of a run
    private Instant runStartedAt ;
    private String item ;
    private Instant startedAt ;
    private Instant endedAt ;
    private boolean success ;

    // Null if it doesn't apply
    private Long bytes ;
    private Integer files ;
    private String message ;

    // Of a database: the restore point, and "<table>\t<rows>" for each table
    private String snapshotId ;
    private String rowCounts ;
}
