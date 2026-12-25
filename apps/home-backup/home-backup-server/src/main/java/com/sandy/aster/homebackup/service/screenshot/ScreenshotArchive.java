package com.sandy.aster.homebackup.service.screenshot;

import com.sandy.aster.core.api.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * The filed images, in a folder for each month. The folders are the only record
 * of what exists. A month is read again only if its folder has changed.
 */
@Component
@RequiredArgsConstructor
public class ScreenshotArchive {

    private static final String MONTH = "\\d{4}-\\d{2}" ;
    private static final String STAGING = "incoming" ;

    /** @param days Times like "142500" by date, both in order */
    public record Month( String month, int count, long bytes, TreeMap<String, List<String>> days ) {}

    private record Known( FileTime changedAt, Month month ) {}

    private final ScreenshotProperties props ;
    private final Map<String, Known> known = new ConcurrentHashMap<>() ;

    /** Newest first, without empty ones. */
    public List<Month> getMonths() throws IOException {
        if( !props.isConfigured() || !Files.isDirectory( props.archive() ) ) return List.of() ;
        List<Month> months = new ArrayList<>() ;
        try( Stream<Path> folders = Files.list( props.archive() ) ) {
            for( Path folder : folders.filter( ScreenshotArchive::isMonth ).toList() ) {
                Month month = read( folder ) ;
                if( month.count() > 0 ) months.add( month ) ;
            }
        }
        months.sort( ( a, b ) -> b.month().compareTo( a.month() ) ) ;
        return months ;
    }

    public Month getMonth( String month ) throws IOException {
        Path folder = month.matches( MONTH ) && props.isConfigured() ? props.archive().resolve( month ) : null ;
        if( folder == null || !Files.isDirectory( folder ) ) {
            throw new NotFoundException( "There are no screenshots of " + month ) ;
        }
        return read( folder ) ;
    }

    public Optional<LocalDateTime> newest() throws IOException {
        return getMonths().stream().findFirst().flatMap( month -> {
            var day = month.days().lastEntry() ;
            return ScreenshotName.parse( day.getKey() + " " + day.getValue().getLast() + ".png" ) ;
        } ).map( ScreenshotName::takenAt ) ;
    }

    public Path fileOf( ScreenshotName name ) {
        return props.archive().resolve( name.month() ).resolve( name.fileName() ) ;
    }

    /** Where images wait until they have been checked. */
    public Path stagingFolder() {
        return props.archive().resolve( STAGING ) ;
    }

    public int countWaiting() throws IOException {
        if( !props.isConfigured() || !Files.isDirectory( stagingFolder() ) ) return 0 ;
        try( Stream<Path> files = Files.list( stagingFolder() ) ) {
            return (int) files.filter( f -> ScreenshotName.parse( f.getFileName().toString() ).isPresent() ).count() ;
        }
    }

    /**
     * Moves an image to its month, and never replaces another one.
     *
     * @return The filed image
     * @throws IOException if it isn't the expected one, or a different one has
     *         its name. It stays where it is then.
     */
    public Path file( Path staged, ScreenshotName name, String sha256 ) throws IOException {
        if( !Checksum.sha256( staged ).equals( sha256 ) ) {
            throw new IOException( name.fileName() + " differs from the original" ) ;
        }
        Path target = fileOf( name ) ;
        Files.createDirectories( target.getParent() ) ;
        if( Files.exists( target ) ) {
            if( !Checksum.sha256( target ).equals( sha256 ) ) {
                throw new IOException( "A different " + name.fileName() + " is already filed" ) ;
            }
            Files.delete( staged ) ;
        }
        else {
            Files.move( staged, target ) ;
        }
        return target ;
    }

    private Month read( Path folder ) throws IOException {
        String name = folder.getFileName().toString() ;
        // Before the files: a change in between is then found the next time
        FileTime changedAt = Files.getLastModifiedTime( folder ) ;
        Known before = known.get( name ) ;
        if( before != null && before.changedAt().equals( changedAt ) ) return before.month() ;

        TreeMap<String, List<String>> days = new TreeMap<>() ;
        int count = 0 ;
        long bytes = 0 ;
        try( Stream<Path> files = Files.list( folder ) ) {
            for( Path file : (Iterable<Path>) files::iterator ) {
                Optional<ScreenshotName> shot = ScreenshotName.parse( file.getFileName().toString() ) ;
                if( shot.isEmpty() || !shot.get().month().equals( name ) ) continue ;
                days.computeIfAbsent( shot.get().date(), d -> new ArrayList<>() ).add( shot.get().time() ) ;
                bytes += Files.readAttributes( file, BasicFileAttributes.class ).size() ;
                count++ ;
            }
        }
        days.values().forEach( times -> times.sort( null ) ) ;
        Month month = new Month( name, count, bytes, days ) ;
        known.put( name, new Known( changedAt, month ) ) ;
        return month ;
    }

    private static boolean isMonth( Path path ) {
        return path.getFileName().toString().matches( MONTH ) && Files.isDirectory( path ) ;
    }
}
