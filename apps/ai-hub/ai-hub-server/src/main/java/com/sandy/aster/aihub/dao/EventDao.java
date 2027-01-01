package com.sandy.aster.aihub.dao;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

/** What people did. */
@Repository
@RequiredArgsConstructor
public class EventDao {

    // As the page shows it: 'key created'
    private static final String SHOWN_ACTION = "REPLACE( action, '_', ' ' )" ;
    private static final List<String> SEARCHED = List.of( "login_name", SHOWN_ACTION, "target", "detail" ) ;

    public record EventRow( long id, Instant at, String loginName, String action, String target, String detail ) {}

    /** What the list can be sorted by. */
    @RequiredArgsConstructor
    public enum EventSort {
        AT( "at" ), BY( "login_name" ), ACTION( "action" ), TARGET( "target" ), DETAIL( "detail" ) ;

        private final String sql ;
    }

    /**
     * What is null isn't filtered by.
     *
     * @param search Words, each of them in any column
     * @param to     Not included
     */
    public record EventFilter( List<Long> ids, String search, Instant from, Instant to, List<String> by, List<String> action, String target,
                               String detail, Long maxId, EventSort sort, Boolean descending ) {}

    /** What occurs in the list. */
    public record EventChoices( List<String> people, List<String> actions ) {}

    private final JdbcClient db ;

    public void insert( Instant at, String user, String action, String target, String detail ) {
        db.sql( "INSERT INTO hub_event ( at, login_name, action, target, detail ) VALUES ( ?, ?, ?, ?, ? )" )
          .params( Times.utc( at ), user, action, target, detail ).update() ;
    }

    public Found<EventRow> find( EventFilter f, int offset, int count ) {
        return where( f ).page( db, "hub_event", Where.order( f.sort() == null ? null : f.sort().sql, f.descending() ), offset, count, EventDao::event ) ;
    }

    public EventChoices choices() {
        return new EventChoices( db.sql( "SELECT DISTINCT login_name FROM hub_event ORDER BY login_name" ).query( String.class ).list(),
                                 db.sql( "SELECT DISTINCT action FROM hub_event ORDER BY action" ).query( String.class ).list() ) ;
    }

    /** @return How many there were */
    public int delete( EventFilter f ) {
        Where w = where( f ) ;
        return db.sql( "DELETE FROM hub_event" + w.sql() ).params( w.params() ).update() ;
    }

    private static Where where( EventFilter f ) {
        return new Where().oneOf( "id", f.ids() ).search( f.search(), SEARCHED )
                          .add( "at >= ?", Times.utc( f.from() ) ).add( "at < ?", Times.utc( f.to() ) )
                          .oneOf( "login_name", f.by() ).oneOf( "action", f.action() )
                          .contains( "target", f.target() ).contains( "detail", f.detail() ).add( "id <= ?", f.maxId() ) ;
    }

    private static EventRow event( ResultSet rs, int row ) throws SQLException {
        return new EventRow( rs.getLong( "id" ), Times.get( rs, "at" ), rs.getString( "login_name" ), rs.getString( "action" ),
                             rs.getString( "target" ), rs.getString( "detail" ) ) ;
    }
}
