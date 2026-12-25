package com.sandy.aster.homebackup.service.database;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.homebackup.dao.result.BackupResult;
import com.sandy.aster.homebackup.service.database.DatabaseProperties.Server;
import com.sandy.aster.homebackup.service.result.ResultService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Dumps every database and stores the dumps as restore points. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DatabaseBackup {

    public static final String KIND = "databases" ;

    private final DatabaseProperties props ;
    private final DatabaseSettings settings ;
    private final MariaDb mariaDb ;
    private final Restic restic ;
    private final ResultService results ;
    private final AsterProperties aster ;

    /**
     * One result for each database. A failure of one doesn't stop the others.
     * Can be cut off at any time: what it leaves is removed by the next run.
     */
    public List<BackupResult> backUpAll() throws Exception {
        Instant runStartedAt = Instant.now() ;
        Path work = emptyWorkFolder() ;
        restic.removeStaleLocks() ;

        List<Future<List<BackupResult>>> servers = new ArrayList<>() ;
        try( ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor() ) {
            for( Server server : props.servers().values() ) {
                servers.add( threads.submit( () -> backUp( server, work, runStartedAt ) ) ) ;
            }
        }
        List<BackupResult> all = new ArrayList<>() ;
        for( Future<List<BackupResult>> server : servers ) {
            all.addAll( server.get() ) ;
        }
        return all ;
    }

    public void removeOldRestorePoints() throws IOException, InterruptedException {
        restic.removeOld( settings.getKeepDaily(), settings.getKeepWeekly(), settings.getKeepMonthly() ) ;
    }

    public void checkRepository() throws IOException, InterruptedException {
        restic.check() ;
    }

    private List<BackupResult> backUp( Server server, Path work, Instant runStartedAt ) {
        List<BackupResult> all = new ArrayList<>() ;
        for( String db : server.databases() ) {
            all.add( backUp( server, db, work.resolve( db + ".sql" ), runStartedAt ) ) ;
        }
        return all ;
    }

    private BackupResult backUp( Server server, String db, Path dump, Instant runStartedAt ) {
        BackupResult result = ResultService.begin( KIND, db, runStartedAt ) ;
        try {
            mariaDb.dump( server.credentialsFile(), db, dump ) ;
            result.setBytes( Files.size( dump ) ) ;
            result.setRowCounts( rowCounts( server, db ) ) ;
            result.setSnapshotId( restic.save( db, dump ) ) ;
            log.info( "Backed up {}, {} bytes", db, result.getBytes() ) ;
            return results.end( result, true, null ) ;
        }
        catch( Exception e ) {
            log.error( "Backup of {} failed", db, e ) ;
            if( e instanceof InterruptedException ) Thread.currentThread().interrupt() ;
            return results.end( result, false, e.getMessage() ) ;
        }
        finally {
            dump.toFile().delete() ;
        }
    }

    // Only for the restore test. A backup without them is still a good one
    private String rowCounts( Server server, String db ) throws InterruptedException {
        try {
            return mariaDb.countRows( server.credentialsFile(), db ).entrySet().stream()
                          .map( e -> e.getKey() + "\t" + e.getValue() )
                          .collect( Collectors.joining( "\n" ) ) ;
        }
        catch( IOException e ) {
            log.warn( "Can't count the rows of {}: {}", db, e.getMessage() ) ;
            return null ;
        }
    }

    static Map<String, Long> parseRowCounts( String text ) {
        if( text == null || text.isEmpty() ) return Map.of() ;
        return text.lines().collect( Collectors.toMap(
                line -> line.substring( 0, line.lastIndexOf( '\t' ) ),
                line -> Long.parseLong( line.substring( line.lastIndexOf( '\t' ) + 1 ) ) ) ) ;
    }

    // Dumps are readable text, so nobody else may look into the folder
    private Path emptyWorkFolder() throws IOException {
        Path work = aster.home().resolve( "data" ).resolve( aster.appId() ).resolve( "work" ) ;
        Files.createDirectories( work ) ;
        Files.setPosixFilePermissions( work, PosixFilePermissions.fromString( "rwx------" ) ) ;
        try( Stream<Path> left = Files.list( work ) ) {
            for( Path file : left.filter( f -> f.toString().endsWith( ".sql" ) ).toList() ) {
                Files.delete( file ) ;
            }
        }
        return work ;
    }
}
