package com.sandy.aster.gateway.service.status;

import com.sandy.aster.core.AsterProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/** Reads the files in which applications report on their jobs. */
@Slf4j
@Component
public class JobStatusReader {

    private static final Duration GRACE = Duration.ofMinutes( 5 ) ;

    private final Path statusFolder ;
    private final ObjectMapper mapper ;

    public JobStatusReader( AsterProperties aster, ObjectMapper mapper ) {
        this.statusFolder = aster.home().resolve( "status" ) ;
        this.mapper = mapper ;
    }

    /**
     * What an application says about one of its jobs.
     *
     * @param overall ok, running or failed
     * @param problem Null if there is none
     */
    public record JobStatus( String name, String overall, String headline, Instant lastStart, Instant lastEnd,
                             Instant nextRun, Problem problem ) {}

    /** The worst problem among the application's jobs. */
    public Optional<Problem> findProblem( String appId ) {
        return read( appId ).stream().map( JobStatus::problem ).filter( Objects::nonNull ).sorted().findFirst() ;
    }

    /** Every job, by name. */
    public List<JobStatus> read( String appId ) {
        Path folder = statusFolder.resolve( appId ) ;
        if( !Files.isDirectory( folder ) ) return List.of() ;
        try( Stream<Path> files = Files.list( folder ) ) {
            List<Path> jobs = files.filter( f -> f.toString().endsWith( ".json" ) ).sorted().toList() ;
            return jobs.stream().flatMap( f -> read( f ).stream() ).toList() ;
        }
        catch( IOException e ) {
            log.warn( "Can't read {}", folder, e ) ;
            return List.of( unreadable( "?" ) ) ;
        }
    }

    private Optional<JobStatus> read( Path file ) {
        String name = file.getFileName().toString().replaceFirst( "\\.json$", "" ) ;
        try {
            JsonNode status = mapper.readTree( Files.readString( file ) ) ;
            String overall = status.path( "overall" ).asString( "" ) ;
            Instant next = time( status.path( "next_scheduled" ) ) ;
            Problem problem = switch( overall ) {
                case "running" -> null ;
                case "ok"      -> next != null && next.plus( GRACE ).isBefore( Instant.now() ) ? Problem.JOB_OVERDUE : null ;
                default        -> Problem.JOB_FAILED ;
            } ;
            return Optional.of( new JobStatus( name, overall, status.path( "headline" ).asString( "" ),
                                               time( status.path( "last_run" ).path( "start" ) ),
                                               time( status.path( "last_run" ).path( "end" ) ), next, problem ) ) ;
        }
        catch( NoSuchFileException e ) {
            // The job was removed since the folder was listed
            return Optional.empty() ;
        }
        catch( IOException | JacksonException | DateTimeException e ) {
            log.warn( "Can't read {}: {}", file, e.getMessage() ) ;
            return Optional.of( unreadable( name ) ) ;
        }
    }

    private JobStatus unreadable( String name ) {
        return new JobStatus( name, "failed", "Its status can't be read", null, null, null, Problem.JOB_FAILED ) ;
    }

    private Instant time( JsonNode node ) {
        String text = node.asString( "" ) ;
        return text.isEmpty() ? null : Instant.parse( text ) ;
    }
}
