package com.sandy.aster.aihub.dao;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Conditions of a list that is filtered by its columns. What is null or empty doesn't limit it. */
class Where {

    private final StringBuilder sql = new StringBuilder( " WHERE 1 = 1" ) ;
    private final List<Object> params = new ArrayList<>() ;

    /** @param condition With one '?' */
    Where add( String condition, Object value ) {
        if( value == null || value.toString().isBlank() ) return this ;
        sql.append( " AND " ).append( condition ) ;
        params.add( value ) ;
        return this ;
    }

    Where always( String condition ) {
        sql.append( " AND " ).append( condition ) ;
        return this ;
    }

    Where oneOf( String column, List<?> values ) {
        if( values == null || values.isEmpty() ) return this ;
        sql.append( " AND " ).append( column ).append( " IN ( " ).append( String.join( ", ", Collections.nCopies( values.size(), "?" ) ) ).append( " )" ) ;
        params.addAll( values ) ;
        return this ;
    }

    Where contains( String column, String text ) {
        if( text == null || text.isBlank() ) return this ;
        sql.append( " AND " ).append( like( column ) ) ;
        params.add( pattern( text.strip() ) ) ;
        return this ;
    }

    /** Each word has to be in one of the columns. */
    Where search( String text, List<String> columns ) {
        if( text == null || text.isBlank() ) return this ;
        for( String word : text.strip().split( "\\s+" ) ) {
            sql.append( " AND ( " ).append( String.join( " OR ", columns.stream().map( Where::like ).toList() ) ).append( " )" ) ;
            params.addAll( Collections.nCopies( columns.size(), pattern( word ) ) ) ;
        }
        return this ;
    }

    <T> Found<T> page( JdbcClient db, String table, String order, int offset, int count, RowMapper<T> mapper ) {
        long[] all = db.sql( "SELECT COUNT(*), COALESCE( MAX( id ), 0 ) FROM " + table + sql ).params( params )
                       .query( ( rs, n ) -> new long[] { rs.getLong( 1 ), rs.getLong( 2 ) } ).single() ;
        List<Object> paged = new ArrayList<>( params ) ;
        paged.add( count ) ;
        paged.add( offset ) ;
        List<T> rows = db.sql( "SELECT * FROM " + table + sql + " ORDER BY " + order + " LIMIT ? OFFSET ?" ).params( paged ).query( mapper ).list() ;
        return new Found<>( rows, all[ 0 ], all[ 1 ] ) ;
    }

    String sql() { return sql.toString() ; }

    List<Object> params() { return params ; }

    /** The newest first if the column is null, and among equal ones. Empty ones come last in both directions. */
    static String order( String column, Boolean descending ) {
        return column == null ? "id DESC" : column + " IS NULL, " + column + ( Boolean.TRUE.equals( descending ) ? " DESC" : "" ) + ", id DESC" ;
    }

    private static String like( String column ) { return column + " LIKE ? ESCAPE '!'" ; }

    private static String pattern( String text ) { return "%" + text.replaceAll( "[!%_]", "!$0" ) + "%" ; }
}
