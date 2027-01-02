package com.sandy.aster.aihub.dao;

import com.sandy.aster.aihub.dao.StorageDao.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Jobs and their attempts. */
@Repository
@RequiredArgsConstructor
public class JobDao {

    public record NewJob( long appId, String appName, String callerId, String root, String purpose, String ref, String due,
                          String pinnedModel, String notModel, Long followsId, String requestHash, Long centralVersionId,
                          Long appVersionId, Instant createdAt ) {}

    public record JobRow( long id, long appId, String appName, String callerId, String root, String purpose, String ref, String due,
                          String state, String pinnedModel, String notModel, Long followsId, boolean fromCache, String requestHash,
                          Long centralVersionId, Long appVersionId, Instant createdAt, Instant startedAt, Instant endedAt, int attempts,
                          String model, String tier, String failureKind, String failure, String trafficPath, long requestBytes,
                          long replyBytes, Integer cacheIn, Integer cacheOut, Instant prunedAt ) {}

    public record NewAttempt( long jobId, long appId, int number, String model, String modelId, String gateway, String tier,
                              String reason, Instant startedAt ) {}

    public record AttemptEnd( String outcome, String failureKind, String failure, long elapsedMs, Integer in, Integer cached,
                              Integer out, Integer reasoning, BigDecimal cost, String costSource, Long audioMs ) {}

    public record AttemptRow( long jobId, int number, String model, String modelId, String gateway, String tier, String reason,
                              String outcome, String failureKind, String failure, Instant startedAt, Long elapsedMs, Integer tokensIn,
                              Integer tokensCached, Integer tokensOut, Integer tokensReasoning, BigDecimal cost, String costSource, Long audioMs ) {}

    private static final String TOOK_MS = "TIMESTAMPDIFF( MICROSECOND, created_at, ended_at ) / 1000" ;
    // An answer from the cache is a state of its own in the list
    private static final String SHOWN_STATE = "CASE WHEN from_cache THEN 'CACHED' ELSE state END" ;

    private static final List<String> SEARCHED = List.of( "CAST( id AS CHAR )", "app_name", "root", "purpose", "ref", "model", "tier",
                                                          SHOWN_STATE, "failure", "caller_id" ) ;

    /** What the list can be sorted by. */
    @RequiredArgsConstructor
    public enum Sort {
        ID( "id" ), ASKED( "created_at" ), APP( "app_name" ), ROOT( "root" ), PURPOSE( "purpose" ), REF( "ref" ), MODEL( "model" ),
        TIER( "tier" ), STATE( SHOWN_STATE ), ATTEMPTS( "attempts" ), TOOK( TOOK_MS ) ;

        private final String sql ;
    }

    /**
     * What is null isn't filtered by. Texts only have to be contained, and both ends of a range belong to it, except "to".
     *
     * @param search Words, each of them in any column with text
     * @param state  As in the table, or CACHED
     * @param sort   The newest first if it is null
     */
    public record Filter( List<Long> ids, String search, List<Long> app, String root, String purpose, String ref, String model, List<String> state, List<String> tier,
                          Instant from, Instant to, Long minId, Long maxId, Integer minAttempts, Integer maxAttempts, Long minTook,
                          Long maxTook, Sort sort, Boolean descending ) {}

    public record Sent( String key, int count ) {}

    public record Spent( long appId, BigDecimal cost ) {}

    private final JdbcClient db ;

    public long insert( NewJob j ) {
        GeneratedKeyHolder key = new GeneratedKeyHolder() ;
        db.sql( """
                INSERT INTO ai_job ( app_id, app_name, caller_id, root, purpose, ref, due, state, pinned_model, not_model, follows_id,
                                     request_hash, central_version_id, app_version_id, created_at, traffic_path )
                VALUES ( ?, ?, ?, ?, ?, ?, ?, 'WAITING', ?, ?, ?, ?, ?, ?, ?, '' )""" )
          .params( list( j.appId(), j.appName(), j.callerId(), j.root(), j.purpose(), j.ref(), j.due(), j.pinnedModel(), j.notModel(),
                         j.followsId(), j.requestHash(), j.centralVersionId(), j.appVersionId(), Times.utc( j.createdAt() ) ) )
          .update( key, "id" ) ;
        return key.getKey().longValue() ;
    }

    public void setTraffic( long id, String path, long bytes ) {
        db.sql( "UPDATE ai_job SET traffic_path = ?, request_bytes = ? WHERE id = ?" ).params( path, bytes, id ).update() ;
    }

    public Optional<JobRow> find( long id ) {
        return db.sql( "SELECT * FROM ai_job WHERE id = ?" ).param( id ).query( JobDao::job ).optional() ;
    }

    public Optional<JobRow> findByCallerId( long appId, String callerId ) {
        return db.sql( "SELECT * FROM ai_job WHERE app_id = ? AND caller_id = ?" ).params( appId, callerId ).query( JobDao::job ).optional() ;
    }

    /** The last good answer to the same request. */
    public Optional<JobRow> findCached( long appId, String hash, Instant since ) {
        return db.sql( """
                SELECT * FROM ai_job WHERE request_hash = ? AND app_id = ? AND ended_at >= ? AND state = 'DONE' AND pruned_at IS NULL
                       AND from_cache = FALSE ORDER BY ended_at DESC LIMIT 1""" )
                 .params( hash, appId, Times.utc( since ) ).query( JobDao::job ).optional() ;
    }

    public List<JobRow> findOpen() {
        return db.sql( "SELECT * FROM ai_job WHERE state IN ( 'WAITING', 'RUNNING' ) ORDER BY id" ).query( JobDao::job ).list() ;
    }

    public Found<JobRow> find( Filter f, int offset, int count ) {
        return where( f ).page( db, "ai_job", Where.order( f.sort() == null ? null : f.sort().sql, f.descending() ), offset, count, JobDao::job ) ;
    }

    /** Those of them that ended, with the space they take. */
    public Size endedSize( Filter f ) {
        Where w = where( f ).always( StorageDao.ENDED ) ;
        return db.sql( "SELECT COALESCE( SUM( CASE WHEN pruned_at IS NULL THEN request_bytes + reply_bytes ELSE 0 END ), 0 ), COUNT(*) FROM ai_job" + w.sql() )
                 .params( w.params() ).query( ( rs, n ) -> new Size( "", rs.getLong( 1 ), rs.getLong( 2 ) ) ).single() ;
    }

    public List<JobRow> nextEnded( Filter f, long afterId, int count ) {
        Where w = where( f ).always( StorageDao.ENDED ).add( "id > ?", afterId ) ;
        List<Object> params = new ArrayList<>( w.params() ) ;
        params.add( count ) ;
        return db.sql( "SELECT * FROM ai_job" + w.sql() + " ORDER BY id LIMIT ?" ).params( params ).query( JobDao::job ).list() ;
    }

    private static Where where( Filter f ) {
        return new Where().oneOf( "id", f.ids() ).search( f.search(), SEARCHED )
                          .oneOf( "app_id", f.app() ).contains( "root", f.root() ).contains( "purpose", f.purpose() )
                          .contains( "ref", f.ref() ).contains( "model", f.model() ).oneOf( SHOWN_STATE, f.state() ).oneOf( "tier", f.tier() )
                          .add( "created_at >= ?", Times.utc( f.from() ) ).add( "created_at < ?", Times.utc( f.to() ) )
                          .add( "id >= ?", f.minId() ).add( "id <= ?", f.maxId() )
                          .add( "attempts >= ?", f.minAttempts() ).add( "attempts <= ?", f.maxAttempts() )
                          .add( TOOK_MS + " >= ?", f.minTook() ).add( TOOK_MS + " <= ?", f.maxTook() ) ;
    }

    public void setState( long id, String state, Instant startedAt ) {
        db.sql( "UPDATE ai_job SET state = ?, started_at = COALESCE( started_at, ? ) WHERE id = ?" )
          .params( list( state, Times.utc( startedAt ), id ) ).update() ;
    }

    public void end( long id, String state, String model, String tier, String failureKind, String failure, long resultBytes, Instant now ) {
        db.sql( """
                UPDATE ai_job SET state = ?, model = ?, tier = ?, failure_kind = ?, failure = ?, ended_at = ?,
                       reply_bytes = reply_bytes + ? WHERE id = ?""" )
          .params( list( state, model, tier, failureKind, cut( failure ), Times.utc( now ), resultBytes, id ) ).update() ;
    }

    public void endFromCache( long id, String model, String tier, int in, int out, long resultBytes, Instant now ) {
        db.sql( """
                UPDATE ai_job SET state = 'DONE', from_cache = TRUE, model = ?, tier = ?, cache_in = ?, cache_out = ?, started_at = ?,
                       ended_at = ?, reply_bytes = ? WHERE id = ?""" )
          .params( list( model, tier, in, out, Times.utc( now ), Times.utc( now ), resultBytes, id ) ).update() ;
    }

    public void addBytes( long id, long request, long reply ) {
        db.sql( "UPDATE ai_job SET request_bytes = request_bytes + ?, reply_bytes = reply_bytes + ? WHERE id = ?" )
          .params( request, reply, id ).update() ;
    }

    public void insertAttempt( NewAttempt a ) {
        db.sql( """
                INSERT INTO ai_attempt ( job_id, app_id, number, model, model_id, gateway, tier, reason, outcome, started_at )
                VALUES ( ?, ?, ?, ?, ?, ?, ?, ?, 'RUNNING', ? )""" )
          .params( a.jobId(), a.appId(), a.number(), a.model(), a.modelId(), a.gateway(), a.tier(), cut( a.reason(), 255 ),
                   Times.utc( a.startedAt() ) ).update() ;
        db.sql( "UPDATE ai_job SET attempts = ? WHERE id = ?" ).params( a.number(), a.jobId() ).update() ;
    }

    public void endAttempt( long jobId, int number, AttemptEnd e ) {
        db.sql( """
                UPDATE ai_attempt SET outcome = ?, failure_kind = ?, failure = ?, elapsed_ms = ?, tokens_in = ?, tokens_cached = ?,
                       tokens_out = ?, tokens_reasoning = ?, cost = ?, cost_source = ?, audio_ms = ? WHERE job_id = ? AND number = ?""" )
          .params( list( e.outcome(), e.failureKind(), cut( e.failure() ), e.elapsedMs(), e.in(), e.cached(), e.out(), e.reasoning(),
                         e.cost(), e.costSource(), e.audioMs(), jobId, number ) ).update() ;
    }

    public List<AttemptRow> attemptsOf( long jobId ) {
        return db.sql( "SELECT * FROM ai_attempt WHERE job_id = ? ORDER BY number" ).param( jobId ).query( JobDao::attempt ).list() ;
    }

    public int interruptAttempts() {
        return db.sql( "UPDATE ai_attempt SET outcome = 'INTERRUPTED', failure = 'The hub was stopped' WHERE outcome = 'RUNNING'" ).update() ;
    }

    /** @param column One of model, gateway, or the application with its model */
    public List<Sent> sentSince( Instant since, String column ) {
        String key = switch( column ) {
            case "model" -> "model" ;
            case "gateway" -> "gateway" ;
            case "app" -> "CONCAT( app_id, '/', model )" ;
            default -> throw new IllegalArgumentException( column ) ;
        } ;
        return db.sql( "SELECT " + key + " AS k, COUNT(*) AS n FROM ai_attempt WHERE started_at >= ? GROUP BY " + key )
                 .param( Times.utc( since ) ).query( ( rs, n ) -> new Sent( rs.getString( "k" ), rs.getInt( "n" ) ) ).list() ;
    }

    public List<Spent> spentSince( Instant since ) {
        return db.sql( "SELECT app_id, SUM( cost ) AS cost FROM ai_attempt WHERE started_at >= ? AND cost > 0 GROUP BY app_id" )
                 .param( Times.utc( since ) ).query( ( rs, n ) -> new Spent( rs.getLong( "app_id" ), rs.getBigDecimal( "cost" ) ) ).list() ;
    }

    public void addImage( long jobId, String hash, long bytes, String type, Instant now ) {
        db.sql( "INSERT IGNORE INTO audit_image ( hash, bytes, media_type, first_used_at ) VALUES ( ?, ?, ?, ? )" )
          .params( hash, bytes, type, Times.utc( now ) ).update() ;
        db.sql( "INSERT IGNORE INTO ai_job_image ( job_id, hash ) VALUES ( ?, ? )" ).params( jobId, hash ).update() ;
    }

    public Optional<String> imageType( long jobId, String hash ) {
        return db.sql( "SELECT i.media_type FROM audit_image i JOIN ai_job_image j ON j.hash = i.hash WHERE j.job_id = ? AND i.hash = ?" )
                 .params( jobId, hash ).query( String.class ).optional() ;
    }

    // List.of() takes no nulls
    private static List<Object> list( Object... values ) { return new ArrayList<>( java.util.Arrays.asList( values ) ) ; }

    private static String cut( String text ) { return cut( text, 1000 ) ; }

    private static String cut( String text, int max ) { return text == null || text.length() <= max ? text : text.substring( 0, max - 1 ) + "…" ; }

    static JobRow job( ResultSet rs, int row ) throws SQLException {
        return new JobRow( rs.getLong( "id" ), rs.getLong( "app_id" ), rs.getString( "app_name" ), rs.getString( "caller_id" ),
                rs.getString( "root" ), rs.getString( "purpose" ), rs.getString( "ref" ), rs.getString( "due" ), rs.getString( "state" ),
                rs.getString( "pinned_model" ), rs.getString( "not_model" ), Times.longOf( rs, "follows_id" ), rs.getBoolean( "from_cache" ),
                rs.getString( "request_hash" ), Times.longOf( rs, "central_version_id" ), Times.longOf( rs, "app_version_id" ),
                Times.get( rs, "created_at" ), Times.get( rs, "started_at" ), Times.get( rs, "ended_at" ), rs.getInt( "attempts" ),
                rs.getString( "model" ), rs.getString( "tier" ), rs.getString( "failure_kind" ), rs.getString( "failure" ),
                rs.getString( "traffic_path" ), rs.getLong( "request_bytes" ), rs.getLong( "reply_bytes" ), Times.intOf( rs, "cache_in" ),
                Times.intOf( rs, "cache_out" ), Times.get( rs, "pruned_at" ) ) ;
    }

    private static AttemptRow attempt( ResultSet rs, int row ) throws SQLException {
        return new AttemptRow( rs.getLong( "job_id" ), rs.getInt( "number" ), rs.getString( "model" ), rs.getString( "model_id" ),
                rs.getString( "gateway" ), rs.getString( "tier" ), rs.getString( "reason" ), rs.getString( "outcome" ),
                rs.getString( "failure_kind" ), rs.getString( "failure" ), Times.get( rs, "started_at" ), Times.longOf( rs, "elapsed_ms" ),
                Times.intOf( rs, "tokens_in" ), Times.intOf( rs, "tokens_cached" ), Times.intOf( rs, "tokens_out" ),
                Times.intOf( rs, "tokens_reasoning" ), rs.getBigDecimal( "cost" ), rs.getString( "cost_source" ), Times.longOf( rs, "audio_ms" ) ) ;
    }
}
