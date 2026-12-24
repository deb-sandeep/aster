package com.sandy.testapp;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@SpringBootTest( classes = TestApp.class,
                 webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = { "aster.app-id=db-web-test-app",
                                "aster.home=target/aster-home-${test.fork:f0}" } )
abstract class DbWebTestBase {

    record Reply( int status, JsonNode body ) {
        JsonNode data() { return body.at( "/data" ) ; }
        String message() { return body.at( "/executionResult/message" ).asString() ; }
    }

    static final String GUEST = null ;

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;

    private final HttpClient client = HttpClient.newHttpClient() ;

    /** @param userId The user making the call, or GUEST */
    Reply call( String userId, String method, String path, String body ) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + path ) )
                .header( "Content-Type", "application/json" )
                .method( method, body == null ? HttpRequest.BodyPublishers.noBody()
                                              : HttpRequest.BodyPublishers.ofString( body ) ) ;
        if( userId != null ) {
            b.header( "X-Aster-User-Id", userId ).header( "X-Aster-User", "user" + userId ) ;
        }
        HttpResponse<String> r = client.send( b.build(), HttpResponse.BodyHandlers.ofString() ) ;
        return new Reply( r.statusCode(), mapper.readTree( r.body() ) ) ;
    }
}
