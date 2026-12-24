package com.sandy.aster.core.db.internal;

import org.flywaydb.core.Flyway;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Creates core's tables, then runs the application's own migrations. Each has
 * its own history table, so their version numbers are independent.
 */
public class CoreMigration implements FlywayMigrationStrategy {

    // Not under db/migration, which the application's pass reads in full
    static final String LOCATION = "classpath:db/aster-core" ;
    static final String HISTORY_TABLE = "core_schema_history" ;
    static final String SCHEMA_PREFIX = "aster_" ;

    @Override
    public void migrate( Flyway appFlyway ) {
        DataSource dataSource = appFlyway.getConfiguration().getDataSource() ;
        checkSchema( schemaOf( dataSource ) ) ;

        Flyway.configure( appFlyway.getConfiguration().getClassLoader() )
              .dataSource( dataSource )
              .locations( LOCATION )
              .table( HISTORY_TABLE )
              .baselineOnMigrate( true )
              .baselineVersion( "0" )
              .load()
              .migrate() ;

        appFlyway.migrate() ;
    }

    /** A wrong address must not create tables in another project's schema. */
    static void checkSchema( String schema ) {
        if( schema == null || !schema.startsWith( SCHEMA_PREFIX ) ) {
            throw new IllegalStateException( "Refusing to use schema '" + schema +
                    "': its name must start with '" + SCHEMA_PREFIX + "'" ) ;
        }
    }

    private String schemaOf( DataSource dataSource ) {
        try( Connection c = dataSource.getConnection() ) {
            return c.getCatalog() ;
        }
        catch( SQLException e ) {
            throw new IllegalStateException( "Can't connect to the database", e ) ;
        }
    }
}
