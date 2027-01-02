package com.sandy.aster.aihub.dao;

import com.sandy.aster.aihub.dao.JobDao.JobRow;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Sizes of the audit, and its pruning. */
@Repository
@RequiredArgsConstructor
public class StorageDao {

    public record Size( String name, long bytes, long count ) {}

    public record Sample( LocalDate day, long used, long free ) {}

    static final String ENDED = " state NOT IN ( 'WAITING', 'RUNNING' ) " ;

    private final JdbcClient db ;

    public Size requests() { return size( "SELECT 'Requests', COALESCE( SUM( request_bytes ), 0 ), COUNT(*) FROM ai_job WHERE pruned_at IS NULL" ) ; }

    public Size replies() { return size( "SELECT 'Replies', COALESCE( SUM( reply_bytes ), 0 ), COUNT(*) FROM ai_job WHERE pruned_at IS NULL" ) ; }

    public Size images() { return size( "SELECT 'Images and recordings', COALESCE( SUM( bytes ), 0 ), COUNT(*) FROM audit_image" ) ; }

    public List<Size> byApp() {
        return sizes( """
                SELECT app_name, SUM( request_bytes + reply_bytes ) AS b, COUNT(*) FROM ai_job WHERE pruned_at IS NULL
                GROUP BY app_name ORDER BY b DESC""" ) ;
    }

    public List<Size> byMonth() {
        return sizes( """
                SELECT SUBSTRING( traffic_path, 1, 7 ) AS m, SUM( request_bytes + reply_bytes ), COUNT(*) FROM ai_job WHERE pruned_at IS NULL
                GROUP BY SUBSTRING( traffic_path, 1, 7 ) ORDER BY m DESC""" ) ;
    }

    public void saveSample( LocalDate day, long used, long free ) {
        db.sql( "DELETE FROM storage_sample WHERE day = ?" ).param( day ).update() ;
        db.sql( "INSERT INTO storage_sample ( day, used_bytes, free_bytes ) VALUES ( ?, ?, ? )" ).params( day, used, free ).update() ;
    }

    public List<Sample> samplesSince( LocalDate day ) {
        return db.sql( "SELECT * FROM storage_sample WHERE day >= ? ORDER BY day" ).param( day )
                 .query( ( rs, n ) -> new Sample( rs.getObject( "day", LocalDate.class ), rs.getLong( "used_bytes" ), rs.getLong( "free_bytes" ) ) )
                 .list() ;
    }

    /** @param appName Null for all, also of those that were renamed or removed */
    public Size prunable( Instant from, Instant to, String appName, boolean rows ) {
        return db.sql( "SELECT '', COALESCE( SUM( CASE WHEN pruned_at IS NULL THEN request_bytes + reply_bytes ELSE 0 END ), 0 ), COUNT(*) FROM ai_job"
                       + where( rows ) )
                 .params( Times.utc( from ), Times.utc( to ), appName == null ? "" : appName, appName == null ? "" : appName )
                 .query( ( rs, n ) -> new Size( "", rs.getLong( 2 ), rs.getLong( 3 ) ) ).single() ;
    }

    public List<JobRow> nextToPrune( Instant from, Instant to, String appName, boolean rows, long afterId, int count ) {
        String app = appName == null ? "" : appName ;
        return db.sql( "SELECT * FROM ai_job" + where( rows ) + " AND id > ? ORDER BY id LIMIT ?" )
                 .params( Times.utc( from ), Times.utc( to ), app, app, afterId, count ).query( JobDao::job ).list() ;
    }

    private static String where( boolean rows ) {
        return " WHERE created_at >= ? AND created_at < ? AND ( ? = '' OR app_name = ? ) AND" + ENDED + ( rows ? "" : "AND pruned_at IS NULL" ) ;
    }

    public void markPruned( long jobId, Instant now ) {
        db.sql( "UPDATE ai_job SET pruned_at = ? WHERE id = ?" ).params( Times.utc( now ), jobId ).update() ;
        db.sql( "DELETE FROM ai_job_image WHERE job_id = ?" ).param( jobId ).update() ;
    }

    /** Replaces the rows of a job by a line in the totals of its day. */
    public void removeRows( long jobId, int zoneOffsetSeconds ) {
        db.sql( """
                INSERT INTO usage_day ( day, app_name, root, purpose, model, tier, requests, failures, tokens_in, tokens_out, cost, audio_ms )
                SELECT DATE( DATE_ADD( a.started_at, INTERVAL ? SECOND ) ), j.app_name, j.root, COALESCE( j.purpose, '' ), a.model, a.tier,
                       COUNT(*), SUM( CASE WHEN a.outcome = 'OK' THEN 0 ELSE 1 END ), COALESCE( SUM( a.tokens_in ), 0 ),
                       COALESCE( SUM( a.tokens_out ), 0 ), COALESCE( SUM( a.cost ), 0 ), COALESCE( SUM( a.audio_ms ), 0 )
                FROM ai_attempt a JOIN ai_job j ON j.id = a.job_id WHERE j.id = ?
                GROUP BY DATE( DATE_ADD( a.started_at, INTERVAL ? SECOND ) ), j.app_name, j.root, COALESCE( j.purpose, '' ), a.model, a.tier""" )
          .params( zoneOffsetSeconds, jobId, zoneOffsetSeconds ).update() ;
        db.sql( "DELETE FROM ai_attempt WHERE job_id = ?" ).param( jobId ).update() ;
        db.sql( "DELETE FROM ai_job_image WHERE job_id = ?" ).param( jobId ).update() ;
        db.sql( "DELETE FROM ai_job WHERE id = ?" ).param( jobId ).update() ;
    }

    /** Makes one line of all with the same day, application, root, purpose and model. */
    public void compactTotals() {
        List<Object[]> lines = db.sql( """
                SELECT day, app_name, root, purpose, model, tier, SUM( requests ), SUM( failures ), SUM( tokens_in ), SUM( tokens_out ), SUM( cost ),
                       SUM( audio_ms )
                FROM usage_day GROUP BY day, app_name, root, purpose, model, tier HAVING COUNT(*) > 1""" )
                .query( ( rs, n ) -> {
                    Object[] line = new Object[ 12 ] ;
                    line[ 0 ] = rs.getObject( 1, LocalDate.class ) ;
                    for( int i = 1 ; i < line.length ; i++ ) line[ i ] = rs.getObject( i + 1 ) ;
                    return line ;
                } ).list() ;
        for( Object[] l : lines ) {
            db.sql( "DELETE FROM usage_day WHERE day = ? AND app_name = ? AND root = ? AND purpose = ? AND model = ? AND tier = ?" )
              .params( l[ 0 ], l[ 1 ], l[ 2 ], l[ 3 ], l[ 4 ], l[ 5 ] ).update() ;
            db.sql( """
                    INSERT INTO usage_day ( day, app_name, root, purpose, model, tier, requests, failures, tokens_in, tokens_out, cost, audio_ms )
                    VALUES ( ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ? )""" ).params( l ).update() ;
        }
    }

    public List<String> unusedImages() {
        return db.sql( """
                SELECT i.hash FROM audit_image i LEFT JOIN ai_job_image j ON j.hash = i.hash WHERE j.job_id IS NULL LIMIT 1000""" )
                 .query( String.class ).list() ;
    }

    /** @return False if a job uses it again */
    public boolean removeImage( String hash ) {
        return db.sql( "DELETE FROM audit_image WHERE hash = ? AND NOT EXISTS ( SELECT 1 FROM ai_job_image j WHERE j.hash = ? )" )
                 .params( hash, hash ).update() > 0 ;
    }

    private Size size( String sql ) { return sizes( sql ).getFirst() ; }

    private List<Size> sizes( String sql ) {
        return db.sql( sql ).query( ( rs, n ) -> new Size( rs.getString( 1 ), rs.getLong( 2 ), rs.getLong( 3 ) ) ).list() ;
    }
}
