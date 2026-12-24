package com.sandy.aster.gateway.routing;

import com.sandy.aster.core.api.NotFoundException;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;
import org.springframework.web.util.UriUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.regex.Pattern;

/** Answers with a file from an SPA's folder. */
final class SpaFiles {

    private static final String INDEX = "index.html" ;

    // As named by Angular's production build, e.g. main-EXLW6V3R.js
    private static final Pattern HASHED = Pattern.compile( ".+-[A-Z0-9]{8}\\.[a-z0-9]+" ) ;
    private static final Pattern HAS_EXTENSION = Pattern.compile( ".+\\.[A-Za-z0-9]{1,10}" ) ;

    private SpaFiles() {}

    /** @param path Within the SPA, still encoded. Empty or starts with '/'. */
    static ServerResponse serve( ServerRequest request, Path folder, String path ) throws IOException {
        Path file = find( folder, UriUtils.decode( path, StandardCharsets.UTF_8 ) ) ;

        // Not by date alone: after a rollback, the older file is the new one
        String etag = "\"" + Long.toHexString( Files.getLastModifiedTime( file ).toMillis() ) + "-" +
                      Long.toHexString( Files.size( file ) ) + "\"" ;
        var unchanged = request.checkNotModified( etag ) ;
        if( unchanged.isPresent() ) return unchanged.get() ;

        CacheControl caching = HASHED.matcher( file.getFileName().toString() ).matches()
                ? CacheControl.maxAge( Duration.ofDays( 365 ) ).immutable()
                : CacheControl.noCache() ;
        MediaType type = MediaTypeFactory.getMediaType( file.getFileName().toString() )
                .orElse( MediaType.APPLICATION_OCTET_STREAM ) ;
        return ServerResponse.ok().contentType( type ).cacheControl( caching ).eTag( etag )
                .body( new FileSystemResource( file ) ) ;
    }

    private static Path find( Path folder, String path ) throws IOException {
        String relative = path.startsWith( "/" ) ? path.substring( 1 ) : path ;
        Path file = null ;
        try {
            file = folder.resolve( relative ).normalize() ;
        }
        catch( InvalidPathException e ) {
            // Not found, below
        }
        if( file != null && Files.isRegularFile( file ) &&
            file.toRealPath().startsWith( folder.toRealPath() ) ) {
            return file ;
        }

        // The address of a page inside the SPA. A missing script must not get
        // a page as its answer.
        String name = relative.substring( relative.lastIndexOf( '/' ) + 1 ) ;
        Path index = folder.resolve( INDEX ) ;
        if( HAS_EXTENSION.matcher( name ).matches() || !Files.isRegularFile( index ) ) {
            throw new NotFoundException( "Not found" ) ;
        }
        return index ;
    }
}
