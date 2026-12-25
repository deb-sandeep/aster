package com.sandy.aster.homebackup.service.screenshot;

import com.sandy.aster.homebackup.dao.result.BackupResult;
import com.sandy.aster.homebackup.service.result.ResultService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Fetches new images and files them. An image is deleted at the source only
 * after its filed copy was read again and has the same checksum.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScreenshotPull {

    public static final String KIND = "screenshots" ;
    public static final String ITEM = "all" ;

    private static final int MAX_LISTED = 5 ;

    private final ScreenshotProperties props ;
    private final ScreenshotSettings settings ;
    private final ScreenshotSource source ;
    private final ScreenshotArchive archive ;
    private final ResultService results ;

    /** @return How many images were filed */
    public int pull() throws Exception {
        BackupResult result = ResultService.begin( KIND, ITEM, Instant.now() ) ;
        List<String> problems = new ArrayList<>() ;
        List<String> filed = new ArrayList<>() ;
        long bytes = 0 ;
        try {
            Map<String, String> found = source.list( settings.getMinAgeMinutes() ) ;
            List<String> images = new ArrayList<>() ;
            for( String name : found.keySet() ) {
                if( ScreenshotName.parse( name ).isPresent() ) images.add( name ) ;
                else problems.add( "Unexpected name, left at the source: " + name ) ;
            }
            // Without deleting, the ones from before are found again each time
            if( !props.deleteAtSource() ) images.removeIf( this::isFiled ) ;

            if( !images.isEmpty() ) {
                Files.createDirectories( archive.stagingFolder() ) ;
                copy( images, problems ) ;
                for( String name : images ) {
                    try {
                        bytes += Files.size( file( name, found.get( name ) ) ) ;
                        filed.add( name ) ;
                    }
                    catch( IOException e ) {
                        log.error( "Can't file {}", name, e ) ;
                        problems.add( e.getMessage() ) ;
                    }
                }
                if( props.deleteAtSource() && !filed.isEmpty() ) source.delete( filed ) ;
            }
        }
        catch( Exception e ) {
            problems.add( e.getMessage() ) ;
            if( e instanceof InterruptedException ) Thread.currentThread().interrupt() ;
        }

        result.setFiles( filed.size() ) ;
        result.setBytes( bytes ) ;
        if( !problems.isEmpty() ) {
            String message = shorten( problems ) ;
            results.end( result, false, message ) ;
            throw new IOException( message ) ;
        }
        if( !filed.isEmpty() ) {
            results.end( result, true, filed.getFirst() + " to " + filed.getLast() ) ;
        }
        return filed.size() ;
    }

    private void copy( List<String> images, List<String> problems ) throws InterruptedException {
        try {
            source.copy( images, archive.stagingFolder() ) ;
        }
        catch( IOException e ) {
            // Some may have arrived, and can be filed
            problems.add( e.getMessage() ) ;
        }
    }

    private Path file( String fileName, String sha256 ) throws IOException {
        Path staged = archive.stagingFolder().resolve( fileName ) ;
        if( !Files.exists( staged ) ) throw new IOException( fileName + " didn't arrive" ) ;
        Path filed = archive.file( staged, ScreenshotName.parse( fileName ).orElseThrow(), sha256 ) ;
        if( !Checksum.sha256( filed ).equals( sha256 ) ) {
            throw new IOException( fileName + " was damaged when it was filed" ) ;
        }
        return filed ;
    }

    private boolean isFiled( String fileName ) {
        Optional<ScreenshotName> name = ScreenshotName.parse( fileName ) ;
        return name.isPresent() && Files.exists( archive.fileOf( name.get() ) ) ;
    }

    private static String shorten( List<String> problems ) {
        String text = String.join( "\n", problems.subList( 0, Math.min( MAX_LISTED, problems.size() ) ) ) ;
        return problems.size() <= MAX_LISTED ? text
                                             : text + "\nand " + ( problems.size() - MAX_LISTED ) + " more" ;
    }
}
