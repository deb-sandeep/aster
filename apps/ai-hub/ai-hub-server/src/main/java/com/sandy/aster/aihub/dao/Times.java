package com.sandy.aster.aihub.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Times are stored in UTC, whatever the zone of the server or the driver. */
public final class Times {

    private Times() {}

    public static LocalDateTime utc( Instant at ) { return at == null ? null : LocalDateTime.ofInstant( at, ZoneOffset.UTC ) ; }

    static Instant get( ResultSet rs, String column ) throws SQLException {
        LocalDateTime at = rs.getObject( column, LocalDateTime.class ) ;
        return at == null ? null : at.toInstant( ZoneOffset.UTC ) ;
    }

    static Long longOf( ResultSet rs, String column ) throws SQLException {
        long value = rs.getLong( column ) ;
        return rs.wasNull() ? null : value ;
    }

    static Integer intOf( ResultSet rs, String column ) throws SQLException {
        int value = rs.getInt( column ) ;
        return rs.wasNull() ? null : value ;
    }
}
