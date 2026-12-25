package com.sandy.aster.homebackup.service.database;

import com.sandy.aster.homebackup.dao.result.BackupResult;
import com.sandy.aster.homebackup.service.command.CommandRunner;
import com.sandy.aster.homebackup.service.database.Restic.RestorePoint;
import com.sandy.aster.homebackup.service.result.ResultService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Restores the latest restore point of each database into a test schema, and
 * compares the number of rows with those counted when it was made.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RestoreTest {

    public static final String KIND = "restore-test" ;

    private static final Pattern DEFINER = Pattern.compile( "DEFINER=`[^`]*`@`[^`]*`" ) ;
    private static final int MAX_LISTED = 5 ;

    private final DatabaseProperties props ;
    private final MariaDb mariaDb ;
    private final Restic restic ;
    private final CommandRunner runner ;
    private final ResultService results ;

    public List<BackupResult> testAll() throws IOException, InterruptedException {
        if( props.restoreTest() == null ) {
            throw new IllegalStateException(
                    "Set home-backup.database.restore-test in the external configuration" ) ;
        }
        Instant runStartedAt = Instant.now() ;
        List<RestorePoint> points = restic.getRestorePoints() ;
        List<BackupResult> all = new ArrayList<>() ;
        dropTestSchemas() ;
        try {
            for( String db : props.allDatabases() ) {
                all.add( test( db, points, runStartedAt ) ) ;
            }
        }
        finally {
            dropTestSchemas() ;
        }
        return all ;
    }

    private BackupResult test( String db, List<RestorePoint> points, Instant runStartedAt ) {
        BackupResult result = ResultService.begin( KIND, db, runStartedAt ) ;
        try {
            RestorePoint point = points.stream().filter( p -> p.database().equals( db ) )
                    .reduce( ( a, b ) -> b )
                    .orElseThrow( () -> new IOException( "There is no restore point" ) ) ;
            result.setBytes( point.bytes() ) ;
            Path login = props.restoreTest().credentialsFile() ;
            String schema = schemaOf( db ) ;
            mariaDb.query( login, "CREATE DATABASE `" + schema + "` CHARACTER SET utf8mb4" ) ;
            runner.pipe( restic.read( point ), "SET FOREIGN_KEY_CHECKS=0;\n", forTestSchema(),
                         mariaDb.load( login, schema ) ) ;

            Map<String, Long> expected = results.ofSnapshot( point.id() )
                    .map( r -> DatabaseBackup.parseRowCounts( r.getRowCounts() ) ).orElse( Map.of() ) ;
            String message = compare( expected, mariaDb.countRows( login, schema ) ) ;
            return results.end( result, true, message ) ;
        }
        catch( Exception e ) {
            log.error( "Restore test of {} failed", db, e ) ;
            if( e instanceof InterruptedException ) Thread.currentThread().interrupt() ;
            return results.end( result, false, e.getMessage() ) ;
        }
    }

    /**
     * Rows can differ a little if somebody worked during the dump. A missing
     * table can't be explained like that, and neither can one without its rows.
     */
    static String compare( Map<String, Long> expected, Map<String, Long> restored ) throws IOException {
        if( restored.isEmpty() ) throw new IOException( "Nothing was restored" ) ;
        List<String> lost = new ArrayList<>() ;
        List<String> different = new ArrayList<>() ;
        new TreeMap<>( expected ).forEach( ( table, rows ) -> {
            Long now = restored.get( table ) ;
            if( now == null || now == 0 && rows > 0 ) lost.add( table ) ;
            else if( !now.equals( rows ) ) different.add( table + " " + rows + "/" + now ) ;
        } ) ;
        if( !lost.isEmpty() ) throw new IOException( "Missing or empty: " + shorten( lost ) ) ;

        long rows = restored.values().stream().mapToLong( Long::longValue ).sum() ;
        String message = restored.size() + " tables, " + rows + " rows" ;
        if( expected.isEmpty() ) return message + ", nothing to compare with" ;
        return message + ( different.isEmpty() ? ", all as at the source"
                                               : ", different at the source: " + shorten( different ) ) ;
    }

    /**
     * The dump says which database it is for. Without those lines, it goes where
     * the connection points. The login couldn't write to the real one anyway.
     */
    UnaryOperator<String> forTestSchema() {
        List<String> databases = props.allDatabases() ;
        Pattern reference = Pattern.compile( "`(" + String.join( "|", databases ) + ")`\\." ) ;
        String replacement = "`" + props.restoreTest().schemaPrefix() + "$1`." ;
        return line -> {
            // Data, which can contain anything
            if( line.startsWith( "INSERT" ) || line.startsWith( "(" ) ) return line ;
            if( line.startsWith( "CREATE DATABASE" ) || line.startsWith( "USE `" ) ) return null ;
            return reference.matcher( DEFINER.matcher( line ).replaceAll( "" ) ).replaceAll( replacement ) ;
        } ;
    }

    private void dropTestSchemas() throws IOException, InterruptedException {
        StringBuilder sql = new StringBuilder( "SET FOREIGN_KEY_CHECKS=0;" ) ;
        for( String db : props.allDatabases() ) {
            sql.append( "DROP DATABASE IF EXISTS `" ).append( schemaOf( db ) ).append( "`;" ) ;
        }
        mariaDb.query( props.restoreTest().credentialsFile(), sql.toString() ) ;
    }

    private String schemaOf( String db ) {
        return props.restoreTest().schemaPrefix() + db ;
    }

    private static String shorten( List<String> list ) {
        String text = String.join( ", ", list.subList( 0, Math.min( MAX_LISTED, list.size() ) ) ) ;
        return list.size() <= MAX_LISTED ? text : text + " and " + ( list.size() - MAX_LISTED ) + " more" ;
    }
}
