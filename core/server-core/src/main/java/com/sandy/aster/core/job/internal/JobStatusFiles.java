package com.sandy.aster.core.job.internal;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Writes one file per job, which the gateway reads. A problem with a status
 * file is logged and never fails the job itself.
 */
@Slf4j
class JobStatusFiles {

    private static final String SUFFIX = ".json" ;

    private final Path folder ;
    private final ObjectMapper mapper ;

    JobStatusFiles( Path folder, ObjectMapper mapper ) {
        this.folder = folder ;
        this.mapper = mapper ;
    }

    void write( String job, JobRun lastRun, Instant next, Map<String, Object> detail ) {
        Map<String, Object> status = new LinkedHashMap<>() ;
        status.put( "job", job ) ;
        status.put( "overall", overall( lastRun ) ) ;
        status.put( "headline", headline( lastRun ) ) ;
        status.put( "last_run", lastRun == null ? null : times( lastRun ) ) ;
        status.put( "next_scheduled", next == null ? null : next.toString() ) ;
        status.put( "detail", detail ) ;

        // Written aside and renamed, so a reader never sees half a file
        try {
            Files.createDirectories( folder ) ;
            Path temp = Files.createTempFile( folder, job, ".tmp" ) ;
            try {
                Files.writeString( temp, mapper.writeValueAsString( status ) ) ;
                Files.move( temp, folder.resolve( job + SUFFIX ),
                            StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING ) ;
            }
            finally {
                Files.deleteIfExists( temp ) ;
            }
        }
        catch( IOException | RuntimeException e ) {
            log.error( "Can't write the status file of job {}", job, e ) ;
        }
    }

    /** A job that no longer exists would look overdue for ever. */
    void removeOthers( Set<String> jobs ) {
        if( !Files.isDirectory( folder ) ) return ;
        try( Stream<Path> files = Files.list( folder ) ) {
            for( Path f : files.toList() ) {
                String name = f.getFileName().toString() ;
                if( name.endsWith( SUFFIX ) &&
                    !jobs.contains( name.substring( 0, name.length() - SUFFIX.length() ) ) ) {
                    Files.delete( f ) ;
                }
            }
        }
        catch( IOException e ) {
            log.error( "Can't clean up status files in {}", folder, e ) ;
        }
    }

    private String overall( JobRun run ) {
        if( run == null ) return "ok" ;
        return switch( run.getResult() ) {
            case JobRun.RUNNING -> "running" ;
            case JobRun.SUCCESS -> "ok" ;
            default             -> "failed" ;
        } ;
    }

    private String headline( JobRun run ) {
        if( run == null ) return "Not run yet" ;
        if( JobRun.RUNNING.equals( run.getResult() ) ) return "Running" ;
        String remarks = run.getRemarks() ;
        return remarks == null ? "" : remarks.lines().findFirst().orElse( "" ) ;
    }

    private Map<String, Object> times( JobRun run ) {
        Map<String, Object> times = new LinkedHashMap<>() ;
        times.put( "start", run.getStartedAt().toString() ) ;
        times.put( "end", run.getEndedAt() == null ? null : run.getEndedAt().toString() ) ;
        return times ;
    }
}
