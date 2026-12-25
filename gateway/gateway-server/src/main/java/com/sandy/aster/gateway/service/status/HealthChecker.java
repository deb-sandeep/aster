package com.sandy.aster.gateway.service.status;

import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.registry.HostedApp;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Asks every application's server whether it is healthy. */
@Slf4j
@Component
@RequiredArgsConstructor
public class HealthChecker {

    private static final Duration TIMEOUT = Duration.ofSeconds( 2 ) ;

    /** @param failures How many checks in a row have failed */
    public record Check( Instant at, int failures ) {
        public boolean isOk() { return failures == 0 ; }
    }

    private final AppRegistry registry ;

    private final HttpClient client = HttpClient.newBuilder()
            .version( HttpClient.Version.HTTP_1_1 ).connectTimeout( TIMEOUT ).build() ;
    private final Map<String, Check> checks = new ConcurrentHashMap<>() ;

    /** Empty for one that hasn't been checked yet, or has no server. */
    public Optional<Check> last( String appId ) {
        return Optional.ofNullable( checks.get( appId ) ) ;
    }

    @Scheduled( fixedDelay = 5_000, initialDelay = 0 )
    public void checkAll() {
        List<HostedApp> apps = registry.all().stream()
                .filter( a -> a.manifest().server() != null ).toList() ;
        checks.keySet().retainAll( apps.stream().map( HostedApp::id ).toList() ) ;
        // At the same time, so that one that hangs doesn't delay the others
        CompletableFuture.allOf( apps.stream().map( this::check )
                                     .toArray( CompletableFuture[]::new ) ).join() ;
    }

    private CompletableFuture<Void> check( HostedApp app ) {
        Manifest.Server server = app.manifest().server() ;
        HttpRequest request = HttpRequest.newBuilder(
                URI.create( "http://127.0.0.1:" + server.port() + server.healthPath() ) )
                .timeout( TIMEOUT ).build() ;
        return client.sendAsync( request, HttpResponse.BodyHandlers.discarding() )
                     .handle( ( response, error ) -> error == null && response.statusCode() == 200 )
                     .thenAccept( ok -> record( app.id(), ok ) ) ;
    }

    private void record( String id, boolean ok ) {
        Check before = checks.get( id ) ;
        checks.put( id, new Check( Instant.now(), ok ? 0 : before == null ? 1 : before.failures() + 1 ) ) ;
        if( before != null && before.isOk() == ok ) return ;
        if( ok ) log.info( "{} is healthy", id ) ;
        else     log.warn( "{} is down", id ) ;
    }
}
