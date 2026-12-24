package com.sandy.testapp;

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
public final class TestDb {

    /** The test process, since several run at once. Unset when run without Maven's settings. */
    static final String FORK = System.getProperty( "test.fork", "f0" ) ;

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

    public static TestDb fresh( String schema ) throws Exception {
        TestDb db = new TestDb( schema ) ;
        try( Connection c = db.connect( "" ) ; Statement s = c.createStatement() ) {
            s.execute( "DROP DATABASE IF EXISTS " + schema ) ;
            s.execute( "CREATE DATABASE " + schema ) ;
        }
        return db ;
    }

    public void drop() throws SQLException {
        execute( "DROP DATABASE " + schema ) ;
    }

    public String url() { return url( schema ) ; }
    public String username() { return props.getProperty( "aster.dev-db.username" ) ; }
    public String password() { return props.getProperty( "aster.dev-db.password" ) ; }

    public void execute( String sql ) throws SQLException {
        try( Connection c = connect( schema ) ; Statement s = c.createStatement() ) {
            s.execute( sql ) ;
        }
    }

    public String value( String sql ) throws SQLException {
        try( Connection c = connect( schema ) ; Statement s = c.createStatement() ;
             ResultSet rs = s.executeQuery( sql ) ) {
            return rs.next() ? rs.getString( 1 ) : null ;
        }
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
