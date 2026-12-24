package com.sandy.aster.gateway;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Puts applications in the layout that a deployment has. */
public class TestApps {

    private final Path home ;

    public TestApps( Path home ) {
        this.home = home ;
    }

    /** One with an open SPA 'main', a login SPA 'inner' and an operator SPA 'admin'. */
    public static String manifest( String id, int port ) {
        return """
               { "contract": 1, "id": "%s", "name": "%s", "version": "1.0.0", "section": "Tests",
                 "server": { "port": %d },
                 "spas": [ { "id": "main", "name": "Main %s", "icon": "x", "color": "#ffffff", "access": "open" },
                           { "id": "inner", "name": "Inner", "icon": "x", "color": "#ffffff", "access": "login" },
                           { "id": "admin", "name": "Admin", "icon": "x", "color": "#ffffff", "access": "role:operator" } ],
                 "roles": [ "operator" ],
                 "api": { "access": "role:operator",
                          "rules": [ { "path": "/Open/**", "access": "open" },
                                     { "path": "/Login/**", "access": "login" } ] } }
               """.formatted( id, id, port, id ) ;
    }

    /** Writes a release and makes it the current one. */
    public Path release( String folder, String version, String manifest ) throws IOException {
        Path release = home.resolve( "apps" ).resolve( folder ).resolve( "releases" ).resolve( version ) ;
        for( String spa : new String[]{ "main", "inner", "admin" } ) {
            write( release.resolve( "ui/" + spa + "/index.html" ), "<p>" + folder + " " + spa + " " + version + "</p>" ) ;
        }
        write( release.resolve( "ui/main/app-ABCD1234.js" ), "// hashed" ) ;
        write( release.resolve( "ui/main/plain.js" ), "// plain" ) ;
        write( release.resolve( "app.json" ), manifest ) ;
        switchTo( folder, version ) ;
        return release ;
    }

    public void switchTo( String folder, String version ) throws IOException {
        Path current = current( folder ) ;
        Files.deleteIfExists( current ) ;
        Files.createSymbolicLink( current, Path.of( "releases", version ) ) ;
    }

    public Path current( String folder ) {
        return home.resolve( "apps" ).resolve( folder ).resolve( "current" ) ;
    }

    public void status( String appId, String job, String json ) throws IOException {
        write( home.resolve( "status" ).resolve( appId ).resolve( job + ".json" ), json ) ;
    }

    public static void write( Path file, String text ) throws IOException {
        Files.createDirectories( file.getParent() ) ;
        Files.writeString( file, text ) ;
    }
}
