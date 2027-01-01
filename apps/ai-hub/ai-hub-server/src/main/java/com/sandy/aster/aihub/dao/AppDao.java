package com.sandy.aster.aihub.dao;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Applications and their keys. */
@Repository
@RequiredArgsConstructor
public class AppDao {

    /** @param allowedModels JSON list, or null */
    public record AppRow( long id, String name, boolean enabled, String tiers, String allowedModels, BigDecimal dailyBudget,
                          BigDecimal monthlyBudget, boolean mayPin, boolean httpsOnly, int maxWaiting ) {}

    public record KeyRow( long id, long appId, Instant createdAt, Instant lastUsedAt, Instant revokedAt ) {}

    private final JdbcClient db ;

    public List<AppRow> findAll() {
        return db.sql( "SELECT * FROM client_app ORDER BY name" ).query( AppDao::app ).list() ;
    }

    public long insert( AppRow a, Instant now ) {
        GeneratedKeyHolder key = new GeneratedKeyHolder() ;
        db.sql( """
                INSERT INTO client_app ( name, enabled, tiers, allowed_models, daily_budget, monthly_budget, may_pin, https_only,
                                         max_waiting, created_at )
                VALUES ( ?, ?, ?, ?, ?, ?, ?, ?, ?, ? )""" )
          .params( a.name(), a.enabled(), a.tiers(), a.allowedModels(), a.dailyBudget(), a.monthlyBudget(), a.mayPin(), a.httpsOnly(),
                   a.maxWaiting(), Times.utc( now ) ).update( key, "id" ) ;
        return key.getKey().longValue() ;
    }

    public void update( AppRow a ) {
        db.sql( """
                UPDATE client_app SET enabled = ?, tiers = ?, allowed_models = ?, daily_budget = ?, monthly_budget = ?, may_pin = ?,
                       https_only = ?, max_waiting = ? WHERE id = ?""" )
          .params( a.enabled(), a.tiers(), a.allowedModels(), a.dailyBudget(), a.monthlyBudget(), a.mayPin(), a.httpsOnly(),
                   a.maxWaiting(), a.id() ).update() ;
    }

    public List<KeyRow> keysOf( long appId ) {
        return db.sql( "SELECT * FROM client_key WHERE app_id = ? ORDER BY id DESC" ).param( appId ).query( AppDao::key ).list() ;
    }

    public Optional<KeyRow> findKey( String hash ) {
        return db.sql( "SELECT * FROM client_key WHERE key_hash = ? AND revoked_at IS NULL" ).param( hash ).query( AppDao::key ).optional() ;
    }

    public void insertKey( long appId, String hash, Instant now ) {
        db.sql( "INSERT INTO client_key ( app_id, key_hash, created_at ) VALUES ( ?, ?, ? )" )
          .params( appId, hash, Times.utc( now ) ).update() ;
    }

    public void touchKey( long id, Instant now ) {
        db.sql( "UPDATE client_key SET last_used_at = ? WHERE id = ?" ).params( Times.utc( now ), id ).update() ;
    }

    public int revokeKey( long appId, long id, Instant now ) {
        return db.sql( "UPDATE client_key SET revoked_at = ? WHERE id = ? AND app_id = ? AND revoked_at IS NULL" )
                 .params( Times.utc( now ), id, appId ).update() ;
    }

    private static AppRow app( ResultSet rs, int row ) throws SQLException {
        return new AppRow( rs.getLong( "id" ), rs.getString( "name" ), rs.getBoolean( "enabled" ), rs.getString( "tiers" ),
                           rs.getString( "allowed_models" ), rs.getBigDecimal( "daily_budget" ), rs.getBigDecimal( "monthly_budget" ),
                           rs.getBoolean( "may_pin" ), rs.getBoolean( "https_only" ), rs.getInt( "max_waiting" ) ) ;
    }

    private static KeyRow key( ResultSet rs, int row ) throws SQLException {
        return new KeyRow( rs.getLong( "id" ), rs.getLong( "app_id" ), Times.get( rs, "created_at" ), Times.get( rs, "last_used_at" ),
                           Times.get( rs, "revoked_at" ) ) ;
    }
}
