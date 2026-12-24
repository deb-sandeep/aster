package com.sandy.testapp;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.FileAppender;
import org.junit.jupiter.api.AfterAll;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

/** Calls a running server over HTTP, so filters and headers are real. */
@SpringBootTest( classes = TestApp.class,
                 webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = { "aster.app-id=test-app",
                                "aster.home=target/aster-home-${test.fork:f0}",
                                "logging.level.com.sandy=debug" } )
abstract class WebTestBase {

    private static TestDb db ;

    @DynamicPropertySource
    static void database( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_web_" + TestDb.FORK + "_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
    }

    @AfterAll
    static void dropSchema() throws Exception {
        db.drop() ;
    }

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;

    private final HttpClient client = HttpClient.newHttpClient() ;

    HttpResponse<String> get( String path, String... headers ) throws Exception {
        HttpRequest.Builder b = request( path ) ;
        if( headers.length > 0 ) b.headers( headers ) ;
        return client.send( b.build(), HttpResponse.BodyHandlers.ofString() ) ;
    }

    HttpResponse<String> post( String path, String json ) throws Exception {
        return client.send( request( path ).header( "Content-Type", "application/json" )
                                    .POST( HttpRequest.BodyPublishers.ofString( json ) )
                                    .build(),
                            HttpResponse.BodyHandlers.ofString() ) ;
    }

    JsonNode json( HttpResponse<String> response ) {
        return mapper.readTree( response.body() ) ;
    }

    String message( HttpResponse<String> response ) {
        return json( response ).at( "/executionResult/message" ).asString() ;
    }

    // Asks the logger, since the tests start several servers in one process and
    // these share one log file. A real server has its process to itself.
    String log() throws IOException {
        Logger root = ( Logger )LoggerFactory.getLogger( Logger.ROOT_LOGGER_NAME ) ;
        return Files.readString( Path.of( ( ( FileAppender<?> )root.getAppender( "FILE" ) ).getFile() ) ) ;
    }

    private HttpRequest.Builder request( String path ) {
        return HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + path ) ) ;
    }
}
