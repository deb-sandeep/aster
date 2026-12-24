package com.sandy.testapp;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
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
                                "aster.home=target/aster-home",
                                "logging.level.com.sandy=debug" } )
abstract class WebTestBase {

    static final Path LOG = Path.of( "target/aster-home/logs/test-app/app.log" ) ;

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

    String log() throws IOException {
        return Files.readString( LOG ) ;
    }

    private HttpRequest.Builder request( String path ) {
        return HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + path ) ) ;
    }
}
