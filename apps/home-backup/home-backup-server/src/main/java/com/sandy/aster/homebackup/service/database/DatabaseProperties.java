package com.sandy.aster.homebackup.service.database;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * @param servers      By a name for people. Empty if databases aren't backed up
 * @param repository   The restic repository, which must exist
 * @param passwordFile Of the repository
 * @param resticHost   Host name in the restore points. Retention goes by it
 */
@ConfigurationProperties( "home-backup.database" )
public record DatabaseProperties( Map<String, Server> servers, Path repository, Path passwordFile,
                                  @DefaultValue( "aster" ) String resticHost, RestoreTest restoreTest ) {

    /** @param credentialsFile For MariaDB's programs, with [client] host, user and password */
    public record Server( Path credentialsFile, List<String> databases ) {}

    /** @param schemaPrefix Test schemas are this and the database's name */
    public record RestoreTest( Path credentialsFile, String schemaPrefix ) {}

    public DatabaseProperties {
        servers = servers == null ? Map.of() : servers ;
        for( Server server : servers.values() ) {
            for( String db : server.databases() ) {
                if( !db.matches( "[A-Za-z0-9_]+" ) ) {
                    throw new IllegalArgumentException( "Not a name of a database: " + db ) ;
                }
            }
        }
        if( !servers.isEmpty() && ( repository == null || passwordFile == null ) ) {
            throw new IllegalArgumentException(
                    "home-backup.database needs a repository and a password-file" ) ;
        }
        // Everything with this prefix is dropped by the restore test
        if( restoreTest != null && !restoreTest.schemaPrefix().matches( "aster_[a-z0-9_]+_" ) ) {
            throw new IllegalArgumentException(
                    "home-backup.database.restore-test.schema-prefix must begin with aster_ and end with _" ) ;
        }
    }

    public boolean isConfigured() {
        return !servers.isEmpty() ;
    }

    public List<String> allDatabases() {
        return servers.values().stream().flatMap( s -> s.databases().stream() ).toList() ;
    }
}
