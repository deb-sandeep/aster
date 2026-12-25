package com.sandy.aster.gateway.service.log;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.session.UserRoles;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

/**
 * The log files of applications and the gateway. A file is always found by
 * comparing names with those that exist: what a browser sends never becomes
 * part of a path.
 */
@Service
@RequiredArgsConstructor
public class LogService {

    private static final String CURRENT = "app.log" ;
    private static final String OUTPUT = "launchd.log" ;
    private static final String PACKED = ".gz" ;

    private static final int PART = 256 * 1024 ;
    private static final int MAX_NEW = 1024 * 1024 ;
    // With a filter, a part can have few entries or none
    private static final int ENOUGH_ENTRIES = 200 ;
    private static final int MAX_SCANNED = 8 * 1024 * 1024 ;
    // Core starts a new file after 10 MB
    private static final int MAX_UNPACKED = 64 * 1024 * 1024 ;
    private static final int MAX_FOUND = 500 ;

    public record LogFile( String name, long size, Instant modifiedAt ) {}

    /**
     * @param start     Position of the first entry. 0 if there is nothing before it.
     * @param end       Position after the last one
     * @param key       Tells this file from one that takes its name later
     * @param restarted The file has begun again since the position that was asked for
     */
    public record LogPart( long start, long end, String key, boolean restarted, List<LogEntry> entries ) {}

    public record Found( String file, LogEntry entry ) {}

    /** @param hasMore Older ones were left out */
    public record SearchResult( List<Found> found, boolean hasMore ) {}

    private interface Source {
        long size() ;
        byte[] read( long from, int length ) throws IOException ;
    }

    private final AsterProperties aster ;
    private final AppRegistry registry ;
    private final AuditService audit ;

    // ---------------- Files --------------------------------------------------

    /** The current ones first, then the newest first. */
    public List<LogFile> getFiles( String appId ) {
        return list( appId ).stream().map( p -> {
            try {
                return new LogFile( p.getFileName().toString(), Files.size( p ), Files.getLastModifiedTime( p ).toInstant() ) ;
            }
            catch( IOException e ) {
                // Deleted since it was listed
                return null ;
            }
        } ).filter( Objects::nonNull ).toList() ;
    }

    private List<Path> list( String appId ) {
        if( !appId.equals( UserRoles.GATEWAY ) && registry.find( appId ).isEmpty() ) {
            throw new NotFoundException( "Application " + appId + " not found" ) ;
        }
        Path folder = aster.home().resolve( "logs" ).resolve( appId ) ;
        if( !Files.isDirectory( folder ) ) return List.of() ;
        try( Stream<Path> files = Files.list( folder ) ) {
            return files.filter( p -> Files.isRegularFile( p, LinkOption.NOFOLLOW_LINKS ) )
                        .sorted( Comparator.comparingInt( this::rank )
                                           .thenComparing( p -> p.getFileName().toString(), Comparator.reverseOrder() ) )
                        .toList() ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }

    private int rank( Path p ) {
        return switch( p.getFileName().toString() ) {
            case CURRENT -> 0 ;
            case OUTPUT  -> 1 ;
            default      -> 2 ;
        } ;
    }

    private Path find( String appId, String name ) {
        return list( appId ).stream().filter( p -> p.getFileName().toString().equals( name ) ).findFirst()
                            .orElseThrow( () -> new NotFoundException( "There is no such log file" ) ) ;
    }

    // ---------------- Reading ------------------------------------------------

    /**
     * The end of a file, or what comes before a position.
     *
     * @param before Null for the end
     * @param level  The mildest level that is wanted, or null for everything
     */
    public LogPart readBefore( String appId, String name, Long before, String level ) {
        checkLevel( level ) ;
        return withSource( find( appId, name ), ( source, key ) -> readBefore( source, key, before, level, false ) ) ;
    }

    /**
     * What was added since a position.
     *
     * @param key As returned with that position
     */
    public LogPart readAfter( String appId, String name, long after, String key, String level ) {
        checkLevel( level ) ;
        return withSource( find( appId, name ), ( source, currentKey ) -> {
            if( !currentKey.equals( key ) || after > source.size() || after < 0 ) {
                return readBefore( source, currentKey, null, level, true ) ;
            }
            byte[] bytes = source.read( after, ( int )Math.min( source.size() - after, MAX_NEW ) ) ;
            // A line that is being written is left for the next time
            int length = afterLastLine( bytes ) ;
            if( length == 0 && bytes.length == MAX_NEW ) length = bytes.length ;
            return new LogPart( after, after + length, currentKey, false,
                                wanted( new String( bytes, 0, length, StandardCharsets.UTF_8 ), level ) ) ;
        } ) ;
    }

    private LogPart readBefore( Source source, String key, Long before, String level, boolean restarted ) throws IOException {
        long end = before == null ? endOfLastLine( source ) : Math.clamp( before, 0, source.size() ) ;
        long start = end ;
        Deque<List<LogEntry>> parts = new ArrayDeque<>() ;
        int count = 0 ;
        while( start > 0 && count < ENOUGH_ENTRIES && end - start < MAX_SCANNED ) {
            long from = Math.max( 0, start - PART ) ;
            byte[] bytes = source.read( from, ( int )( start - from ) ) ;
            int skipped = from == 0 ? 0 : beginningOfEntry( bytes ) ;
            List<LogEntry> entries = wanted( new String( bytes, skipped, bytes.length - skipped, StandardCharsets.UTF_8 ), level ) ;
            parts.addFirst( entries ) ;
            count += entries.size() ;
            start = from + skipped ;
        }
        return new LogPart( start, end, key, restarted, parts.stream().flatMap( List::stream ).toList() ) ;
    }

    // Positions count bytes, so the text is looked at as one character per byte
    private int beginningOfEntry( byte[] bytes ) {
        String text = new String( bytes, StandardCharsets.ISO_8859_1 ) ;
        int entry = LogParser.firstEntry( text ) ;
        if( entry >= 0 ) return entry ;
        int line = text.indexOf( '\n' ) + 1 ;
        return line < bytes.length ? line : 0 ;
    }

    private int afterLastLine( byte[] bytes ) {
        for( int i = bytes.length; i > 0; i-- ) {
            if( bytes[ i - 1 ] == '\n' ) return i ;
        }
        return 0 ;
    }

    private long endOfLastLine( Source source ) throws IOException {
        long from = Math.max( 0, source.size() - PART ) ;
        byte[] bytes = source.read( from, ( int )( source.size() - from ) ) ;
        int length = afterLastLine( bytes ) ;
        return length == 0 ? source.size() : from + length ;
    }

    private List<LogEntry> wanted( String text, String level ) {
        return LogParser.parse( text ).stream().filter( e -> LogParser.isWanted( e, level ) ).toList() ;
    }

    private void checkLevel( String level ) {
        if( level != null && !LogParser.isLevel( level ) ) throw new InvalidRequestException( "Unknown level" ) ;
    }

    private interface Reading {
        LogPart read( Source source, String key ) throws IOException ;
    }

    private LogPart withSource( Path file, Reading reading ) {
        try {
            String key = String.valueOf( Files.getAttribute( file, "unix:ino" ) ) ;
            if( isPacked( file ) ) {
                byte[] all ;
                try( InputStream in = open( file ) ) {
                    all = in.readNBytes( MAX_UNPACKED ) ;
                }
                return reading.read( new Source() {
                    @Override public long size() { return all.length ; }
                    @Override public byte[] read( long from, int length ) {
                        return Arrays.copyOfRange( all, ( int )from, ( int )from + length ) ;
                    }
                }, key ) ;
            }
            try( FileChannel channel = FileChannel.open( file, StandardOpenOption.READ ) ) {
                long size = channel.size() ;
                return reading.read( new Source() {
                    @Override public long size() { return size ; }
                    @Override public byte[] read( long from, int length ) throws IOException {
                        ByteBuffer buffer = ByteBuffer.allocate( length ) ;
                        while( buffer.hasRemaining() && channel.read( buffer, from + buffer.position() ) >= 0 ) ;
                        // Shorter if the file was emptied meanwhile
                        return Arrays.copyOf( buffer.array(), buffer.position() ) ;
                    }
                }, key ) ;
            }
        }
        catch( NoSuchFileException e ) {
            throw new NotFoundException( "There is no such log file" ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }

    private boolean isPacked( Path file ) {
        return file.getFileName().toString().endsWith( PACKED ) ;
    }

    private InputStream open( Path file ) throws IOException {
        InputStream in = Files.newInputStream( file ) ;
        try {
            return isPacked( file ) ? new GZIPInputStream( in ) : in ;
        }
        catch( IOException e ) {
            in.close() ;
            throw e ;
        }
    }

    /** The caller closes it. */
    public InputStream download( String appId, String name ) {
        try {
            return open( find( appId, name ) ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }

    // ---------------- Searching ----------------------------------------------

    /**
     * The newest first.
     *
     * @param text Any part of an entry, whatever its case
     * @param name Null for all files
     */
    public SearchResult search( String appId, String text, String name, String level ) {
        checkLevel( level ) ;
        if( text == null || text.isBlank() ) throw new InvalidRequestException( "What should be searched for?" ) ;
        List<Path> files = name == null || name.isBlank() ? list( appId ) : List.of( find( appId, name ) ) ;
        List<Found> found = new ArrayList<>() ;
        boolean more = false ;
        for( Path file : files ) {
            // One more than there is room for, to know whether there are more
            Deque<LogEntry> last = new ArrayDeque<>() ;
            int room = MAX_FOUND - found.size() + 1 ;
            try {
                scan( file, text.strip().toLowerCase(), level, last, room ) ;
            }
            catch( NoSuchFileException e ) {
                // It was deleted since
                continue ;
            }
            catch( IOException e ) {
                throw new UncheckedIOException( e ) ;
            }
            if( last.size() == room ) {
                more = true ;
                last.removeFirst() ;
            }
            List<LogEntry> newestFirst = new ArrayList<>( last ) ;
            Collections.reverse( newestFirst ) ;
            newestFirst.forEach( e -> found.add( new Found( file.getFileName().toString(), e ) ) ) ;
            if( more ) break ;
        }
        return new SearchResult( found, more ) ;
    }

    private void scan( Path file, String text, String level, Deque<LogEntry> last, int room ) throws IOException {
        // Not Files.newBufferedReader, which gives up at a byte that isn't UTF-8
        try( BufferedReader in = new BufferedReader( new InputStreamReader( open( file ), StandardCharsets.UTF_8 ) ) ) {
            StringBuilder entry = new StringBuilder() ;
            for( String line ; ( line = in.readLine() ) != null ; ) {
                if( LogParser.startsEntry( line ) ) {
                    keep( entry, text, level, last, room ) ;
                    entry.setLength( 0 ) ;
                }
                // Output without a time could otherwise become one endless entry
                if( entry.length() < PART ) entry.append( line ).append( '\n' ) ;
            }
            keep( entry, text, level, last, room ) ;
        }
    }

    private void keep( StringBuilder text, String wanted, String level, Deque<LogEntry> last, int room ) {
        String whole = text.toString().stripTrailing() ;
        if( !whole.toLowerCase().contains( wanted ) ) return ;
        LogEntry entry = LogParser.toEntry( whole ) ;
        if( !LogParser.isWanted( entry, level ) ) return ;
        if( last.size() == room ) last.removeFirst() ;
        last.addLast( entry ) ;
    }

    // ---------------- Cleaning -----------------------------------------------

    /** Empties the files in use, which the server goes on writing to, and deletes the others. */
    public void clean( String appId ) {
        try {
            for( Path file : list( appId ) ) {
                if( rank( file ) < 2 ) {
                    try( FileChannel channel = FileChannel.open( file, StandardOpenOption.WRITE ) ) {
                        channel.truncate( 0 ) ;
                    }
                }
                else {
                    Files.deleteIfExists( file ) ;
                }
            }
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
        audit.record( "LOGS_CLEANED", appId, null ) ;
    }
}
