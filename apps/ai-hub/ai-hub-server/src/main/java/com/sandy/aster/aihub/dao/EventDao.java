package com.sandy.aster.aihub.dao;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/** What people did. */
@Repository
@RequiredArgsConstructor
public class EventDao {

    public record EventRow( long id, Instant at, String loginName, String action, String target, String detail ) {}

    private final JdbcClient db ;

    public void insert( Instant at, String user, String action, String target, String detail ) {
        db.sql( "INSERT INTO hub_event ( at, login_name, action, target, detail ) VALUES ( ?, ?, ?, ?, ? )" )
          .params( Times.utc( at ), user, action, target, detail ).update() ;
    }

    public List<EventRow> latest( int count ) {
        return db.sql( "SELECT * FROM hub_event ORDER BY id DESC LIMIT ?" ).param( count )
                 .query( ( rs, n ) -> new EventRow( rs.getLong( "id" ), Times.get( rs, "at" ), rs.getString( "login_name" ),
                         rs.getString( "action" ), rs.getString( "target" ), rs.getString( "detail" ) ) ).list() ;
    }
}
