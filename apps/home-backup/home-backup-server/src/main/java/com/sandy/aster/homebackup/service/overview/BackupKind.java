package com.sandy.aster.homebackup.service.overview;

/** A kind of backup. Each bean of this type is on the overview, and its age is watched. */
public interface BackupKind {

    /** Also the path of its page. */
    String id() ;

    String displayName() ;

    /** The job that makes the backup. */
    String jobName() ;

    KindStatus status() ;
}
