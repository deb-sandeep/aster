-- Which run a result belongs to: all results of a run have the same start.
-- Can be empty, so that the previous release could still write to the table
ALTER TABLE backup_result ADD COLUMN run_started_at DATETIME(3) ;

-- Each kind has the name of its job
UPDATE backup_result
   SET run_started_at = COALESCE(
           ( SELECT MAX( j.started_at ) FROM core_job_run j
              WHERE j.job_name = backup_result.kind AND j.started_at <= backup_result.started_at ),
           started_at ) ;

CREATE INDEX ix_backup_result_run ON backup_result ( kind, run_started_at ) ;
