package com.sandy.aster.aihub.service.audit;

import com.sandy.aster.core.AsterProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The evidence: what was asked, sent, received and answered, as plain files
 * that can be read without the hub. Each image is there once.
 */
@Slf4j
@Component
public class TrafficFiles {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern( "yyyy-MM/dd" ).withZone( ZoneId.systemDefault() ) ;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern( "HHmmss-SSS" ).withZone( ZoneId.systemDefault() ) ;
    private static final String HASH = "[0-9a-f]{64}" ;

    private final Path root ;

    public TrafficFiles( AsterProperties aster ) {
        this.root = aster.home().resolve( "data" ).resolve( aster.appId() ).resolve( "traffic" ) ;
    }

    /** What the names of all files of a job begin with. */
    public String pathFor( String appName, long jobId, Instant at ) {
        return DAY.format( at ) + "/" + appName.replaceAll( "[^A-Za-z0-9._-]", "_" ) + "/" + TIME.format( at ) + "-j" + jobId ;
    }

    /** @return The bytes written */
    public long write( String path, String part, String content ) throws IOException {
        byte[] bytes = content.getBytes( StandardCharsets.UTF_8 ) ;
        writeWhole( fileOf( path, part ), bytes ) ;
        return bytes.length ;
    }

    public String read( String path, String part ) throws IOException {
        return Files.readString( fileOf( path, part ) ) ;
    }

    public boolean exists( String path, String part ) { return Files.exists( fileOf( path, part ) ) ; }

    /** @return The bytes written, 0 if the image was there */
    public long writeImage( String hash, byte[] image ) throws IOException {
        Path file = imageOf( hash ) ;
        if( Files.exists( file ) ) return 0 ;
        writeWhole( file, image ) ;
        return image.length ;
    }

    public byte[] readImage( String hash ) throws IOException { return Files.readAllBytes( imageOf( hash ) ) ; }

    long imageBytes( String hash ) { return imageOf( hash ).toFile().length() ; }

    void deleteImageQuietly( String hash ) {
        try { Files.deleteIfExists( imageOf( hash ) ) ; }
        catch( IOException e ) { log.warn( "Image {} can't be deleted: {}", hash, e.toString() ) ; }
    }

    /** Deletes every file of a job. */
    public void delete( String path, int attempts ) throws IOException {
        Files.deleteIfExists( fileOf( path, "request" ) ) ;
        Files.deleteIfExists( fileOf( path, "result" ) ) ;
        for( int n = 1 ; n <= attempts ; n++ ) {
            Files.deleteIfExists( fileOf( path, "a" + n + ".sent" ) ) ;
            Files.deleteIfExists( fileOf( path, "a" + n + ".received" ) ) ;
        }
    }

    /** Deletes the folders of a day that have become empty. */
    public void deleteEmptyFolders( String path ) throws IOException {
        for( Path p = inside( path ).getParent() ; p != null && !p.equals( root.normalize() ) ; p = p.getParent() ) {
            if( !Files.isDirectory( p ) ) continue ;
            try( Stream<Path> children = Files.list( p ) ) {
                if( children.findAny().isPresent() ) return ;
            }
            Files.delete( p ) ;
        }
    }

    /** @return Bytes of all files, as they are on the disk */
    public long usedBytes() throws IOException {
        Files.createDirectories( root ) ;
        long[] sum = { 0 } ;
        Files.walkFileTree( root, new SimpleFileVisitor<>() {
            @Override public FileVisitResult visitFile( Path file, BasicFileAttributes a ) {
                sum[ 0 ] += a.size() ;
                return FileVisitResult.CONTINUE ;
            }
            // Deleted while we look
            @Override public FileVisitResult visitFileFailed( Path file, IOException e ) { return FileVisitResult.CONTINUE ; }
        } ) ;
        return sum[ 0 ] ;
    }

    /** Fails if nothing can be written. */
    void probe() throws IOException {
        Path file = root.resolve( ".probe" ) ;
        writeWhole( file, new byte[] { 1 } ) ;
        Files.deleteIfExists( file ) ;
    }

    public long freeBytes() throws IOException {
        Files.createDirectories( root ) ;
        return Files.getFileStore( root ).getUsableSpace() ;
    }

    public static String hash( byte[] bytes ) {
        try {
            return HexFormat.of().formatHex( MessageDigest.getInstance( "SHA-256" ).digest( bytes ) ) ;
        }
        catch( NoSuchAlgorithmException e ) {
            throw new IllegalStateException( e ) ;
        }
    }

    private void writeWhole( Path file, byte[] bytes ) throws IOException {
        Files.createDirectories( file.getParent() ) ;
        Path temp = file.resolveSibling( "." + UUID.randomUUID() + ".tmp" ) ;
        try {
            Files.write( temp, bytes ) ;
            try {
                Files.move( temp, file, StandardCopyOption.ATOMIC_MOVE ) ;
            }
            catch( AtomicMoveNotSupportedException | FileAlreadyExistsException e ) {
                Files.move( temp, file, StandardCopyOption.REPLACE_EXISTING ) ;
            }
        }
        finally {
            Files.deleteIfExists( temp ) ;
        }
    }

    private Path fileOf( String path, String part ) { return inside( path + "." + part + ".json" ) ; }

    private Path imageOf( String hash ) {
        if( !hash.matches( HASH ) ) throw new IllegalArgumentException( "Not a hash: " + hash ) ;
        return root.resolve( "images" ).resolve( hash.substring( 0, 2 ) ).resolve( hash ) ;
    }

    private Path inside( String path ) {
        Path file = root.resolve( path ).normalize() ;
        if( !file.startsWith( root.normalize() ) ) throw new IllegalArgumentException( "Outside of the audit: " + path ) ;
        return file ;
    }
}
