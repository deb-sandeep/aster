package com.sandy.aster.aihub.dao;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Versions of the configuration, keys of gateways, and what is held back. */
@Repository
@RequiredArgsConstructor
public class SetupDao {

    public static final long CENTRAL = 0 ;

    private static final int MAX_VERSIONS = 200 ;

    /** @param content Null in lists */
    public record VersionRow( long id, long appId, String content, String createdBy, Instant createdAt, String note ) {}

    /** @param until Null until somebody ends it */
    public record HoldRow( String target, String kind, String reason, Instant until ) {}

    private final JdbcClient db ;

    public Optional<VersionRow> latest( long appId ) {
        return db.sql( "SELECT * FROM setup_version WHERE app_id = ? ORDER BY id DESC LIMIT 1" ).param( appId )
                 .query( ( rs, n ) -> version( rs, true ) ).optional() ;
    }

    public Optional<VersionRow> find( long id ) {
        return db.sql( "SELECT * FROM setup_version WHERE id = ?" ).param( id ).query( ( rs, n ) -> version( rs, true ) ).optional() ;
    }

    public List<VersionRow> versions( long appId ) {
        return db.sql( "SELECT id, app_id, created_by, created_at, note FROM setup_version WHERE app_id = ? ORDER BY id DESC LIMIT " + MAX_VERSIONS )
                 .param( appId ).query( ( rs, n ) -> version( rs, false ) ).list() ;
    }

    public void insert( long appId, String content, String user, Instant now, String note ) {
        db.sql( "INSERT INTO setup_version ( app_id, content, created_by, created_at, note ) VALUES ( ?, ?, ?, ?, ? )" )
          .params( appId, content, user, Times.utc( now ), note ).update() ;
    }

    public Map<String, String> secrets() {
        return db.sql( "SELECT gateway, secret FROM gateway_secret" )
                 .query( ( rs, n ) -> Map.entry( rs.getString( 1 ), rs.getString( 2 ) ) ).list().stream()
                 .collect( Collectors.toMap( Map.Entry::getKey, Map.Entry::getValue ) ) ;
    }

    public void saveSecret( String gateway, String secret, Instant now ) {
        db.sql( "DELETE FROM gateway_secret WHERE gateway = ?" ).param( gateway ).update() ;
        if( secret == null ) return ;
        db.sql( "INSERT INTO gateway_secret ( gateway, secret, updated_at ) VALUES ( ?, ?, ? )" )
          .params( gateway, secret, Times.utc( now ) ).update() ;
    }

    public List<HoldRow> holds() {
        return db.sql( "SELECT * FROM model_hold" ).query( ( rs, n ) -> new HoldRow( rs.getString( "target" ), rs.getString( "kind" ),
                rs.getString( "reason" ), Times.get( rs, "until_at" ) ) ).list() ;
    }

    public void replaceHolds( List<HoldRow> holds ) {
        db.sql( "DELETE FROM model_hold" ).update() ;
        for( HoldRow h : holds ) {
            db.sql( "INSERT INTO model_hold ( target, kind, reason, until_at ) VALUES ( ?, ?, ?, ? )" )
              .params( h.target(), h.kind(), h.reason(), Times.utc( h.until() ) ).update() ;
        }
    }

    private static VersionRow version( ResultSet rs, boolean content ) throws SQLException {
        return new VersionRow( rs.getLong( "id" ), rs.getLong( "app_id" ), content ? rs.getString( "content" ) : null,
                               rs.getString( "created_by" ), Times.get( rs, "created_at" ), rs.getString( "note" ) ) ;
    }
}
