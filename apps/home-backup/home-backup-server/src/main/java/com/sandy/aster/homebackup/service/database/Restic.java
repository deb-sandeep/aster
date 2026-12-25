package com.sandy.aster.homebackup.service.database;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.homebackup.service.command.Command;
import com.sandy.aster.homebackup.service.command.CommandRunner;
import com.sandy.aster.homebackup.service.command.ProgramPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The repository with the restore points. Each has the tags "mariadb" and the
 * database's name, and contains one file, mariadb/&lt;database>.sql.
 */
@Component
@RequiredArgsConstructor
public class Restic {

    private static final String TAG = "mariadb" ;
    // A restore test reads the repository for about a minute, and nothing can be removed meanwhile
    private static final String LOCK_WAIT = "10m" ;

    /** @param bytes Size of the dump. Null in restore points of old versions of restic */
    public record RestorePoint( String id, String database, Instant takenAt, Long bytes ) {}

    private final CommandRunner runner ;
    private final ProgramPaths programs ;
    private final DatabaseProperties props ;
    private final AsterProperties aster ;
    private final ObjectMapper mapper ;

    /** @return ID of the new restore point */
    public String save( String db, Path dump ) throws IOException, InterruptedException {
        // The same file name every time, so that only what changed takes space
        String output = runner.run( restic( "backup", "--json", "--host", props.resticHost(),
                                            "--tag", TAG, "--tag", db,
                                            "--stdin", "--stdin-filename", fileOf( db ) ).from( dump ) ) ;
        for( String line : output.lines().toList() ) {
            JsonNode node = mapper.readTree( line ) ;
            if( node.path( "message_type" ).asString( "" ).equals( "summary" ) ) {
                return node.path( "snapshot_id" ).asString() ;
            }
        }
        throw new IOException( "restic didn't name the restore point" ) ;
    }

    /** Oldest first. */
    public List<RestorePoint> getRestorePoints() throws IOException, InterruptedException {
        // Without a lock, as reading must not be in the way of a backup
        String json = runner.run( restic( "snapshots", "--json", "--no-lock", "--tag", TAG ) ) ;
        List<RestorePoint> points = new ArrayList<>() ;
        for( JsonNode node : mapper.readTree( json ) ) {
            JsonNode bytes = node.at( "/summary/total_bytes_processed" ) ;
            points.add( new RestorePoint( node.path( "id" ).asString(), databaseOf( node ),
                                          OffsetDateTime.parse( node.path( "time" ).asString() ).toInstant(),
                                          bytes.isMissingNode() ? null : bytes.asLong() ) ) ;
        }
        points.sort( Comparator.comparing( RestorePoint::takenAt ) ) ;
        return points ;
    }

    /** Prints the dump that a restore point contains. */
    public Command read( RestorePoint point ) {
        return restic( "dump", "--quiet", point.id(), "/" + fileOf( point.database() ) ) ;
    }

    public void removeOld( int daily, int weekly, int monthly ) throws IOException, InterruptedException {
        runner.run( restic( "forget", "--quiet", "--host", props.resticHost(), "--tag", TAG,
                            "--group-by", "host,tags", "--keep-daily", "" + daily,
                            "--keep-weekly", "" + weekly, "--keep-monthly", "" + monthly, "--prune" ) ) ;
    }

    public void check() throws IOException, InterruptedException {
        runner.run( restic( "check", "--quiet" ) ) ;
    }

    /** Removes the locks of runs that were cut off. Those of running ones stay. */
    public void removeStaleLocks() throws IOException, InterruptedException {
        runner.run( restic( "unlock", "--quiet" ) ) ;
    }

    private Command restic( String... args ) {
        List<String> all = new ArrayList<>( List.of( programs.restic() ) ) ;
        all.addAll( List.of( args ) ) ;
        all.addAll( List.of( "--retry-lock", LOCK_WAIT ) ) ;
        Path cache = aster.home().resolve( "data" ).resolve( aster.appId() ).resolve( "restic-cache" ) ;
        return Command.of( all ).withEnv( Map.of(
                "RESTIC_REPOSITORY", props.repository().toString(),
                "RESTIC_PASSWORD_FILE", props.passwordFile().toString(),
                "RESTIC_CACHE_DIR", cache.toAbsolutePath().toString() ) ) ;
    }

    private static String fileOf( String db ) {
        return "mariadb/" + db + ".sql" ;
    }

    private static String databaseOf( JsonNode node ) {
        for( JsonNode tag : node.path( "tags" ) ) {
            if( !tag.asString().equals( TAG ) ) return tag.asString() ;
        }
        return "?" ;
    }
}
