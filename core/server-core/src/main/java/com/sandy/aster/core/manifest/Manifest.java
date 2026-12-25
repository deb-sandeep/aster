package com.sandy.aster.core.manifest;

import com.sandy.aster.core.manifest.internal.ManifestReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * An application's app.json. An access value is 'open', 'login' or
 * 'role:&lt;name&gt;'.
 *
 * @param server Null for an application that is only static pages
 * @param api    Null if there is no server
 */
public record Manifest( int contract, String id, String name, String version, String section,
                        Server server, List<Spa> spas, List<Tile> tiles, List<String> roles, Api api ) {

    public record Server( int port, Integer maxHeapMb, String healthPath ) {
        public Server {
            if( maxHeapMb == null ) maxHeapMb = 256 ;
            if( healthPath == null ) healthPath = "/actuator/health" ;
        }
    }

    /** @param tile Whether the SPA has a launchpad tile of its own */
    public record Spa( String id, String name, String icon, String color, String access, Boolean tile ) {
        public Spa {
            if( tile == null ) tile = true ;
        }
    }

    /**
     * One more tile, for a page inside an SPA.
     *
     * @param access Null if the SPA's access is enough. The user needs both.
     */
    public record Tile( String spa, String path, String name, String icon, String color, String access ) {}

    /** @param access Applies when no rule matches */
    public record Api( String access, List<Rule> rules ) {
        public Api {
            rules = rules == null ? List.of() : List.copyOf( rules ) ;
        }
    }

    /** @param methods Empty for all methods */
    public record Rule( List<String> methods, String path, String access ) {
        public Rule {
            methods = methods == null ? List.of() : List.copyOf( methods ) ;
        }
    }

    public Manifest {
        spas  = spas  == null ? List.of() : List.copyOf( spas ) ;
        tiles = tiles == null ? List.of() : List.copyOf( tiles ) ;
        roles = roles == null ? List.of() : List.copyOf( roles ) ;
    }

    /**
     * @throws InvalidManifestException with every problem found
     * @throws IOException if the file can't be read
     */
    public static Manifest read( Path file ) throws IOException {
        return parse( Files.readString( file ) ) ;
    }

    /** @throws InvalidManifestException with every problem found */
    public static Manifest parse( String json ) {
        return ManifestReader.parse( json ) ;
    }
}
