package com.sandy.aster.aihub.dao;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Totals of attempts, with those of pruned ones. Days are those of the server's time zone. */
@Repository
@RequiredArgsConstructor
public class UsageDao {

    public record Line( LocalDate day, String app, String root, String purpose, String model, String tier, long requests, long failures,
                        long tokensIn, long tokensOut, BigDecimal cost, long audioMs ) {}

    public record Reason( String app, String model, String reason, long requests, BigDecimal cost ) {}

    public record Cached( long jobs, long tokensIn, long tokensOut ) {}

    public record Failures( String model, long requests, long failures ) {}

    private final JdbcClient db ;

    public List<Line> lines( Instant from, Instant to, LocalDate fromDay, LocalDate toDay, int offset ) {
        return db.sql( """
                SELECT day, app_name, root, purpose, model, tier, SUM( requests ) AS requests, SUM( failures ) AS failures,
                       SUM( tokens_in ) AS tokens_in, SUM( tokens_out ) AS tokens_out, SUM( cost ) AS cost,
                       SUM( audio_ms ) AS audio_ms
                FROM (
                    SELECT DATE( DATE_ADD( a.started_at, INTERVAL ? SECOND ) ) AS day, j.app_name, j.root, COALESCE( j.purpose, '' ) AS purpose,
                           a.model, a.tier, 1 AS requests, CASE WHEN a.outcome IN ( 'OK', 'RUNNING' ) THEN 0 ELSE 1 END AS failures,
                           COALESCE( a.tokens_in, 0 ) AS tokens_in, COALESCE( a.tokens_out, 0 ) AS tokens_out, COALESCE( a.cost, 0 ) AS cost,
                           COALESCE( a.audio_ms, 0 ) AS audio_ms
                    FROM ai_attempt a JOIN ai_job j ON j.id = a.job_id WHERE a.started_at >= ? AND a.started_at < ?
                    UNION ALL
                    SELECT day, app_name, root, purpose, model, tier, requests, failures, tokens_in, tokens_out, cost, audio_ms
                    FROM usage_day WHERE day >= ? AND day < ?
                ) t
                GROUP BY day, app_name, root, purpose, model, tier ORDER BY day""" )
                 .params( offset, Times.utc( from ), Times.utc( to ), fromDay, toDay )
                 .query( ( rs, n ) -> new Line( rs.getObject( "day", LocalDate.class ), rs.getString( "app_name" ), rs.getString( "root" ),
                         rs.getString( "purpose" ), rs.getString( "model" ), rs.getString( "tier" ), rs.getLong( "requests" ),
                         rs.getLong( "failures" ), rs.getLong( "tokens_in" ), rs.getLong( "tokens_out" ), rs.getBigDecimal( "cost" ),
                         rs.getLong( "audio_ms" ) ) ).list() ;
    }

    /** Why paid models were used. */
    public List<Reason> whyPaid( Instant from, Instant to ) {
        return db.sql( """
                SELECT j.app_name, a.model, a.reason, COUNT(*) AS n, COALESCE( SUM( a.cost ), 0 ) AS cost
                FROM ai_attempt a JOIN ai_job j ON j.id = a.job_id WHERE a.tier = 'PAID' AND a.started_at >= ? AND a.started_at < ?
                GROUP BY j.app_name, a.model, a.reason ORDER BY cost DESC, n DESC LIMIT 200""" )
                 .params( Times.utc( from ), Times.utc( to ) )
                 .query( ( rs, n ) -> new Reason( rs.getString( 1 ), rs.getString( 2 ), rs.getString( 3 ), rs.getLong( 4 ), rs.getBigDecimal( 5 ) ) ).list() ;
    }

    public Cached cached( Instant from, Instant to ) {
        return db.sql( """
                SELECT COUNT(*), COALESCE( SUM( cache_in ), 0 ), COALESCE( SUM( cache_out ), 0 ) FROM ai_job
                WHERE from_cache = TRUE AND created_at >= ? AND created_at < ?""" ).params( Times.utc( from ), Times.utc( to ) )
                 .query( ( rs, n ) -> new Cached( rs.getLong( 1 ), rs.getLong( 2 ), rs.getLong( 3 ) ) ).single() ;
    }

    public List<Failures> failuresSince( Instant since ) {
        return db.sql( """
                SELECT model, COUNT(*), SUM( CASE WHEN outcome = 'FAILED' THEN 1 ELSE 0 END ) FROM ai_attempt
                WHERE started_at >= ? AND outcome <> 'RUNNING' GROUP BY model""" ).param( Times.utc( since ) )
                 .query( ( rs, n ) -> new Failures( rs.getString( 1 ), rs.getLong( 2 ), rs.getLong( 3 ) ) ).list() ;
    }

    /** Of the pruned rows, which the attempts no longer have. */
    public List<Line> prunedCosts( LocalDate fromDay ) {
        return db.sql( "SELECT day, app_name, SUM( cost ) AS cost FROM usage_day WHERE day >= ? GROUP BY day, app_name" ).param( fromDay )
                 .query( ( rs, n ) -> new Line( rs.getObject( "day", LocalDate.class ), rs.getString( "app_name" ), null, null, null, null,
                                                0, 0, 0, 0, rs.getBigDecimal( "cost" ), 0 ) ).list() ;
    }
}
