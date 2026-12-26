package com.sandy.aster.homebackup.service.database;

import com.sandy.aster.homebackup.dao.result.BackupResult;
import com.sandy.aster.homebackup.service.database.Restic.RestorePoint;
import com.sandy.aster.homebackup.service.overview.BackupKind;
import com.sandy.aster.homebackup.service.overview.KindStatus;
import com.sandy.aster.homebackup.service.overview.KindStatus.State;
import com.sandy.aster.homebackup.service.result.ResultService;
import com.sandy.aster.homebackup.service.result.ResultService.Run;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** What the pages show about the databases. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DatabaseService implements BackupKind {

    private static final Duration KEEP = Duration.ofMinutes( 10 ) ;
    private static final int MAX_RUNS = 1000 ;

    /** @param restorePoints Newest first */
    public record DatabaseInfo( String name, String server, List<RestorePoint> restorePoints ) {}

    /** @param error Why the restore points can't be read, or null */
    public record Databases( boolean configured, List<DatabaseInfo> databases, long repositoryBytes,
                             String retention, String error ) {}

    private record Known( Instant at, List<RestorePoint> points ) {}

    private final DatabaseProperties props ;
    private final DatabaseSettings settings ;
    private final Restic restic ;
    private final ResultService results ;

    // A database can only be added by a restart, since the configuration is read then
    private final Instant startedAt = Instant.now() ;

    private volatile Known known ;

    public Databases getDatabases() {
        if( !props.isConfigured() ) return new Databases( false, List.of(), 0, "", null ) ;

        List<RestorePoint> points = List.of() ;
        String error = null ;
        try {
            points = restorePoints() ;
        }
        catch( IOException e ) {
            log.error( "Can't read the restore points", e ) ;
            error = "The restore points can't be read. The log has the reason." ;
        }
        List<DatabaseInfo> databases = new ArrayList<>() ;
        for( var server : props.servers().entrySet() ) {
            for( String db : server.getValue().databases() ) {
                databases.add( new DatabaseInfo( db, server.getKey(), points.reversed().stream()
                        .filter( p -> p.database().equals( db ) ).toList() ) ) ;
            }
        }
        String retention = settings.getKeepDaily() + " daily, " + settings.getKeepWeekly() + " weekly, " +
                           settings.getKeepMonthly() + " monthly" ;
        return new Databases( true, databases, repositoryBytes(), retention, error ) ;
    }

    /**
     * The runs that still matter: those of days that still have a restore point.
     * A failed run may have left none, and is shown as long as daily ones are kept.
     * Newest first.
     */
    public List<Run> getRuns() {
        ZoneId zone = ZoneId.systemDefault() ;
        LocalDate recent = LocalDate.now( zone ).minusDays( settings.getKeepDaily() ) ;
        Set<LocalDate> kept = new HashSet<>() ;
        boolean isUnknown = false ;
        try {
            restorePoints().forEach( p -> kept.add( LocalDate.ofInstant( p.takenAt(), zone ) ) ) ;
        }
        catch( IOException e ) {
            log.error( "Can't read the restore points", e ) ;
            isUnknown = true ;
        }
        List<Instant> starts = results.newestRunStarts( id(), MAX_RUNS ).stream().filter( start -> {
            LocalDate day = LocalDate.ofInstant( start, zone ) ;
            return kept.contains( day ) || day.isAfter( recent ) ;
        } ).toList() ;

        // Without the restore points, it is better to show too many
        boolean showAll = isUnknown ;
        return results.getRuns( id(), starts ).stream()
                .filter( run -> showAll || !run.isSuccess() ||
                                kept.contains( LocalDate.ofInstant( run.startedAt(), zone ) ) )
                .toList() ;
    }

    /** To be called when they have changed. */
    public void forgetRestorePoints() {
        known = null ;
    }

    @Override public String id() { return DatabaseBackup.KIND ; }
    @Override public String displayName() { return "Databases" ; }
    @Override public String jobName() { return "databases" ; }

    @Override
    public KindStatus status() {
        if( !props.isConfigured() ) return KindStatus.notConfigured() ;

        List<String> failed = new ArrayList<>() ;
        List<String> old = new ArrayList<>() ;
        List<String> never = new ArrayList<>() ;
        List<String> untried = new ArrayList<>() ;
        Instant oldest = null ;
        Instant limit = Instant.now().minus( Duration.ofHours( settings.getMaxAgeHours() ) ) ;
        for( String db : props.allDatabases() ) {
            Optional<Instant> last = results.lastSuccess( id(), db ).map( BackupResult::getEndedAt ) ;
            if( last.isEmpty() ) {
                // Every run leaves a result for each database, also if it fails
                if( results.last( id(), db ).isEmpty() ) untried.add( db ) ;
                else never.add( db ) ;
            }
            else {
                if( last.get().isBefore( limit ) ) old.add( db ) ;
                if( oldest == null || last.get().isBefore( oldest ) ) oldest = last.get() ;
            }
            if( results.last( id(), db ).filter( r -> !r.isSuccess() ).isPresent() ) failed.add( db ) ;
        }
        // New ones get the time until the next nightly run. Without any backup, something else is wrong
        boolean isWaiting = oldest != null && startedAt.isAfter( limit ) ;
        if( !isWaiting ) never.addAll( untried ) ;

        // Of all databases together: only as good as the oldest one
        Instant lastSuccess = never.isEmpty() && untried.isEmpty() ? oldest : null ;
        long bytes = repositoryBytes() ;
        if( !never.isEmpty() ) {
            return new KindStatus( State.NEVER, "Never backed up: " + String.join( ", ", never ), lastSuccess, bytes ) ;
        }
        if( !old.isEmpty() ) {
            return new KindStatus( State.STALE, "No backup for more than " + settings.getMaxAgeHours() +
                                   " hours: " + String.join( ", ", old ), lastSuccess, bytes ) ;
        }
        if( !failed.isEmpty() ) {
            return new KindStatus( State.FAILED, "The last backup failed: " + String.join( ", ", failed ),
                                   lastSuccess, bytes ) ;
        }
        if( !untried.isEmpty() ) {
            return new KindStatus( State.WAITING, "Waiting for the first backup: " + String.join( ", ", untried ),
                                   lastSuccess, bytes ) ;
        }
        return new KindStatus( State.OK, props.allDatabases().size() + " databases backed up", lastSuccess, bytes ) ;
    }

    private List<RestorePoint> restorePoints() throws IOException {
        Known current = known ;
        if( current == null || current.at().isBefore( Instant.now().minus( KEEP ) ) ) {
            try {
                current = new Known( Instant.now(), restic.getRestorePoints() ) ;
            }
            catch( InterruptedException e ) {
                Thread.currentThread().interrupt() ;
                throw new IOException( "Interrupted", e ) ;
            }
            known = current ;
        }
        return current.points() ;
    }

    private long repositoryBytes() {
        if( !Files.isDirectory( props.repository() ) ) return 0 ;
        try( Stream<Path> files = Files.walk( props.repository() ) ) {
            // A backup can remove a file in between
            return files.mapToLong( f -> f.toFile().isFile() ? f.toFile().length() : 0 ).sum() ;
        }
        catch( IOException | UncheckedIOException e ) {
            log.warn( "Can't measure the repository: {}", e.toString() ) ;
            return 0 ;
        }
    }
}
