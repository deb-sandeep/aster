package com.sandy.aster.gateway.service.registry;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.manifest.InvalidManifestException;
import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.gateway.service.access.AccessRules;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PatternParseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Finds the applications under $ASTER_HOME/apps and keeps the registry up to
 * date. A new version that has a problem never replaces one that works.
 */
@Slf4j
@Component
public class AppScanner implements SmartInitializingSingleton {

    private static final String GATEWAY = "gateway" ;

    // Changes when another release goes live, or its manifest is edited
    private record Version( Path release, FileTime modified, long size ) {}

    private static class ProblemException extends Exception {
        ProblemException( String message ) { super( message ) ; }
    }

    private final AppRegistry registry ;
    private final Path appsFolder ;
    private final int gatewayPort ;
    private final ApplicationEventPublisher events ;

    private final Map<String, Version> versions = new HashMap<>() ;
    private final Map<String, String> problems = new HashMap<>() ;

    // What is found at the start isn't news
    private boolean started = false ;

    public AppScanner( AppRegistry registry, AsterProperties aster,
                       @Value( "${server.port}" ) int gatewayPort, ApplicationEventPublisher events ) {
        this.registry = registry ;
        this.appsFolder = aster.home().resolve( "apps" ) ;
        this.gatewayPort = gatewayPort ;
        this.events = events ;
    }

    /** The first scan ends before the gateway accepts requests. */
    @Override
    public void afterSingletonsInstantiated() {
        scan() ;
        started = true ;
    }

    @Scheduled( fixedDelay = 2000, initialDelay = 2000 )
    public synchronized void scan() {
        Map<String, Path> releases ;
        try {
            releases = findReleases() ;
        }
        catch( IOException e ) {
            // Nothing has changed as far as we know, so nothing goes away
            report( "", "Can't read " + appsFolder + ": " + e.getMessage() ) ;
            return ;
        }
        report( "", null ) ;

        Map<String, HostedApp> next = new HashMap<>( registry.asMap() ) ;
        next.keySet().removeIf( id -> gone( id, releases ) ) ;
        versions.keySet().retainAll( releases.keySet() ) ;
        problems.keySet().removeIf( id -> !id.isEmpty() && !releases.containsKey( id ) ) ;

        releases.forEach( ( id, release ) -> {
            try {
                Path file = release.resolve( "app.json" ) ;
                Version version = Files.exists( file )
                        ? new Version( release, Files.getLastModifiedTime( file ), Files.size( file ) )
                        : null ;
                // One with a problem is looked at each time, since the cause may be elsewhere
                if( version != null && version.equals( versions.get( id ) ) ) return ;

                HostedApp app = load( id, release, next ) ;
                HostedApp before = next.put( id, app ) ;
                versions.put( id, version ) ;
                report( id, null ) ;
                log.info( "{} {} is live", id, app.manifest().version() ) ;
                publish( id, RegistryEvent.Kind.VERSION,
                         ( before == null ? "" : before.manifest().version() + " to " ) + app.manifest().version() ) ;
            }
            catch( ProblemException | IOException e ) {
                versions.remove( id ) ;
                report( id, e instanceof ProblemException ? e.getMessage() : e.toString() ) ;
            }
        } ) ;
        Map<String, String> found = new HashMap<>( problems ) ;
        found.remove( "" ) ;
        registry.replace( next, found ) ;
    }

    private boolean gone( String id, Map<String, Path> releases ) {
        if( releases.containsKey( id ) ) return false ;
        log.info( "{} is no longer there", id ) ;
        publish( id, RegistryEvent.Kind.REMOVED, null ) ;
        return true ;
    }

    /** By application ID, in order. */
    private Map<String, Path> findReleases() throws IOException {
        Map<String, Path> releases = new TreeMap<>() ;
        if( !Files.isDirectory( appsFolder ) ) return releases ;

        List<Path> folders ;
        try( Stream<Path> list = Files.list( appsFolder ) ) {
            folders = list.toList() ;
        }
        for( Path folder : folders ) {
            Path current = folder.resolve( "current" ) ;
            String id = folder.getFileName().toString() ;
            if( !id.equals( GATEWAY ) && Files.isDirectory( current ) ) {
                releases.put( id, current.toRealPath() ) ;
            }
        }
        return releases ;
    }

    private HostedApp load( String id, Path release, Map<String, HostedApp> others )
            throws ProblemException, IOException {
        Manifest manifest ;
        AccessRules rules ;
        try {
            manifest = Manifest.read( release.resolve( "app.json" ) ) ;
            rules = manifest.api() == null ? null : new AccessRules( manifest.api() ) ;
        }
        catch( InvalidManifestException | PatternParseException e ) {
            throw new ProblemException( "Invalid app.json: " + e.getMessage() ) ;
        }

        if( !manifest.id().equals( id ) ) {
            throw new ProblemException( "app.json has the ID '" + manifest.id() + "'" ) ;
        }
        if( manifest.server() != null ) {
            checkPort( id, manifest.server().port(), others ) ;
        }

        HostedApp app = new HostedApp( manifest, release, rules ) ;
        for( Manifest.Spa spa : manifest.spas() ) {
            if( !Files.isRegularFile( app.spaFolder( spa.id() ).resolve( "index.html" ) ) ) {
                throw new ProblemException( "ui/" + spa.id() + "/index.html is missing" ) ;
            }
        }
        return app ;
    }

    private void checkPort( String id, int port, Map<String, HostedApp> others ) throws ProblemException {
        if( port == gatewayPort ) {
            throw new ProblemException( "Port " + port + " is the gateway's" ) ;
        }
        for( HostedApp other : others.values() ) {
            Manifest.Server server = other.manifest().server() ;
            if( !other.id().equals( id ) && server != null && server.port() == port ) {
                throw new ProblemException( "Port " + port + " is already used by " + other.id() ) ;
            }
        }
    }

    private void publish( String id, RegistryEvent.Kind kind, String detail ) {
        if( started ) events.publishEvent( new RegistryEvent( id, kind, detail ) ) ;
    }

    /** Logs a problem when it appears and when it is solved, not at every scan. */
    private void report( String id, String problem ) {
        String name = id.isEmpty() ? "Applications" : id ;
        if( problem == null ) {
            if( problems.remove( id ) != null ) log.info( "{}: problem solved", name ) ;
        }
        else if( !problem.equals( problems.put( id, problem ) ) ) {
            log.error( "{}: {}{}", name, problem,
                       registry.find( id ).isPresent() ? ". The previous version stays in use." : "" ) ;
            if( !id.isEmpty() ) publish( id, RegistryEvent.Kind.REFUSED, problem ) ;
        }
    }
}
