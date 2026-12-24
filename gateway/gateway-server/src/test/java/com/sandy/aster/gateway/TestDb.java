package com.sandy.aster.gateway;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * A scratch schema on the development database. It is dropped and created
 * again, so any name that isn't clearly a test schema is refused.
 */
final class TestDb {

    private final Properties props = new Properties() ;
    private final String schema ;

    private TestDb( String schema ) throws IOException {
        if( !schema.matches( "aster_[a-z0-9_]+_test" ) ) {
            throw new IllegalArgumentException( "Not a test schema: " + schema ) ;
        }
        this.schema = schema ;

        String file = System.getProperty( "aster.test-db",
                System.getProperty( "user.home" ) + "/.aster/dev-db.properties" ) ;
        try( Reader in = Files.newBufferedReader( Path.of( file ) ) ) {
            props.load( in ) ;
        }
    }

    static TestDb fresh( String schema ) throws Exception {
        TestDb db = new TestDb( schema ) ;
        try( Connection c = db.connect( "" ) ; Statement s = c.createStatement() ) {
            s.execute( "DROP DATABASE IF EXISTS " + schema ) ;
            s.execute( "CREATE DATABASE " + schema ) ;
        }
        return db ;
    }

    void drop() throws SQLException {
        execute( "DROP DATABASE " + schema ) ;
    }

    String url() { return url( schema ) ; }
    String username() { return props.getProperty( "aster.dev-db.username" ) ; }
    String password() { return props.getProperty( "aster.dev-db.password" ) ; }

    void execute( String sql ) throws SQLException {
        try( Connection c = connect( schema ) ; Statement s = c.createStatement() ) {
            s.execute( sql ) ;
        }
    }

    /** @return The first column of the first row */
    String value( String sql ) throws SQLException {
        try( Connection c = connect( schema ) ; Statement s = c.createStatement() ;
             ResultSet r = s.executeQuery( sql ) ) {
            r.next() ;
            return r.getString( 1 ) ;
        }
    }

    /** @return Every column of every row, in the order of their IDs */
    String dump( String table ) throws SQLException {
        StringBuilder all = new StringBuilder() ;
        try( Connection c = connect( schema ) ; Statement s = c.createStatement() ;
             ResultSet r = s.executeQuery( "SELECT * FROM " + table + " ORDER BY id" ) ) {
            while( r.next() ) {
                for( int i = 1; i <= r.getMetaData().getColumnCount(); i++ ) {
                    all.append( r.getString( i ) ).append( '|' ) ;
                }
                all.append( '\n' ) ;
            }
        }
        return all.toString() ;
    }

    private Connection connect( String db ) throws SQLException {
        return DriverManager.getConnection( url( db ), username(), password() ) ;
    }

    private String url( String db ) {
        return "jdbc:mariadb://" + props.getProperty( "aster.dev-db.host" ) + ":" +
               props.getProperty( "aster.dev-db.port" ) + "/" + db +
               "?allowPublicKeyRetrieval=true" ;
    }
}
