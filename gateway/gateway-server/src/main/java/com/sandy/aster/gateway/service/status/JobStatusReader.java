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

    /** The worst problem among the application's jobs. */
    public Optional<Problem> findProblem( String appId ) {
        Path folder = statusFolder.resolve( appId ) ;
        if( !Files.isDirectory( folder ) ) return Optional.empty() ;
        try( Stream<Path> files = Files.list( folder ) ) {
            List<Path> jobs = files.filter( f -> f.toString().endsWith( ".json" ) ).toList() ;
            return jobs.stream().flatMap( f -> problemOf( f ).stream() ).sorted().findFirst() ;
        }
        catch( IOException e ) {
            log.warn( "Can't read {}", folder, e ) ;
            return Optional.of( Problem.JOB_FAILED ) ;
        }
    }

    private Optional<Problem> problemOf( Path file ) {
        try {
            JsonNode status = mapper.readTree( Files.readString( file ) ) ;
            String overall = status.path( "overall" ).asString( "" ) ;
            if( overall.equals( "running" ) ) return Optional.empty() ;
            if( !overall.equals( "ok" ) ) return Optional.of( Problem.JOB_FAILED ) ;

            String next = status.path( "next_scheduled" ).asString( "" ) ;
            boolean overdue = !next.isEmpty() &&
                              Instant.parse( next ).plus( GRACE ).isBefore( Instant.now() ) ;
            return overdue ? Optional.of( Problem.JOB_OVERDUE ) : Optional.empty() ;
        }
        catch( NoSuchFileException e ) {
            // The job was removed since the folder was listed
            return Optional.empty() ;
        }
        catch( IOException | JacksonException | DateTimeException e ) {
            log.warn( "Can't read {}: {}", file, e.getMessage() ) ;
            return Optional.of( Problem.JOB_FAILED ) ;
        }
    }
}
