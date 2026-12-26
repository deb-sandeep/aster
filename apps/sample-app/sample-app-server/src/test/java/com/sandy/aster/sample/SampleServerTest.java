package com.sandy.aster.sample;

import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.sample.service.trouble.TroubleMaker;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Calls the running server over HTTP, with the headers the gateway would set. */
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = "aster.home=target/aster-home" )
class SampleServerTest {

    private record Reply( int status, JsonNode body ) {
        JsonNode data() { return body.at( "/data" ) ; }
        String message() { return body.at( "/executionResult/message" ).asString() ; }
    }

    private static final String GUEST = null ;
    private static final String NOTES = "/Board/Note" ;

    private static TestDb db ;

    @DynamicPropertySource
    static void database( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_sample_app_test" ) ;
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
    @Autowired Environment env ;
    @Autowired TroubleMaker trouble ;

    private final HttpClient client = HttpClient.newHttpClient() ;

    @BeforeEach
    void noNotes() throws Exception {
        db.execute( "DELETE FROM note" ) ;
    }

    @Test
    void theManifestMatchesTheServer() throws Exception {
        Manifest manifest = Manifest.read( Path.of( "../app.json" ) ) ;
        assertThat( manifest.id() ).isEqualTo( env.getProperty( "aster.app-id" ) ) ;
        assertThat( Files.readString( Path.of( "src/main/resources/config/application.properties" ) ) )
                .contains( "server.port=" + manifest.server().port() + "\n" ) ;
    }

    @Test
    void notesAreAddedAndFinished() throws Exception {
        int first = addNote( GUEST, " Buy milk " ) ;
        int second = addNote( "asha", "Call home" ) ;
        assertThat( call( GUEST, "PUT", NOTES + "/" + second + "/Done", null ).status() ).isEqualTo( 200 ) ;

        JsonNode notes = call( GUEST, "GET", NOTES, null ).data() ;
        assertThat( notes.size() ).isEqualTo( 2 ) ;
        assertThat( notes.at( "/0/id" ).asInt() ).isEqualTo( first ) ;
        assertThat( notes.at( "/0/text" ).asString() ).isEqualTo( "Buy milk" ) ;
        assertThat( notes.at( "/0/author" ).asString() ).isEqualTo( "Guest" ) ;
        assertThat( notes.at( "/1/author" ).asString() ).isEqualTo( "asha" ) ;
        assertThat( notes.at( "/1/done" ).asBoolean() ).isTrue() ;

        String doneAt = notes.at( "/1/doneAt" ).asString() ;
        assertThat( call( GUEST, "PUT", NOTES + "/" + second + "/Done", null )
                .data().at( "/doneAt" ).asString() ).isEqualTo( doneAt ) ;
    }

    @Test
    void badRequestsAreRefused() throws Exception {
        assertThat( call( GUEST, "POST", NOTES, note( " " ) ).status() ).isEqualTo( 400 ) ;
        assertThat( call( GUEST, "POST", NOTES, note( "x".repeat( 513 ) ) ).status() ).isEqualTo( 400 ) ;
        Reply unknown = call( GUEST, "PUT", NOTES + "/999999/Done", null ) ;
        assertThat( unknown.status() ).isEqualTo( 404 ) ;
        assertThat( unknown.message() ).isEqualTo( "Note 999999 not found" ) ;
    }

    @Test
    void aChangedLimitAppliesAtOnce() throws Exception {
        addNote( GUEST, "One" ) ;
        set( "maxOpenNotes", "1" ) ;
        try {
            Reply refused = call( GUEST, "POST", NOTES, note( "Two" ) ) ;
            assertThat( refused.status() ).isEqualTo( 409 ) ;
            assertThat( alertFiles() ).anyMatch( f -> f.contains( "\"raise\"" ) && f.contains( "The board is full" ) ) ;
            assertThat( refused.message() ).isEqualTo( "The limit for open notes is 1. Finish one first." ) ;
        }
        finally {
            set( "maxOpenNotes", "50" ) ;
        }
        addNote( GUEST, "Two" ) ;
    }

    @Test
    void tidyDeletesOnlyOldFinishedNotes() throws Exception {
        int old = addNote( GUEST, "Old" ) ;
        int recent = addNote( GUEST, "Recent" ) ;
        int open = addNote( GUEST, "Open" ) ;
        call( GUEST, "PUT", NOTES + "/" + old + "/Done", null ) ;
        call( GUEST, "PUT", NOTES + "/" + recent + "/Done", null ) ;
        db.execute( "UPDATE note SET done_at = '2020-01-01' WHERE id = " + old ) ;
        db.execute( "UPDATE note SET created_at = '2020-01-01' WHERE id = " + open ) ;

        JsonNode run = runTidy() ;
        assertThat( run.at( "/result" ).asString() ).isEqualTo( "SUCCESS" ) ;
        assertThat( run.at( "/remarks" ).asString() ).isEqualTo( "1 note deleted" ) ;

        JsonNode left = call( GUEST, "GET", NOTES, null ).data() ;
        assertThat( left.size() ).isEqualTo( 2 ) ;
        assertThat( left.at( "/0/id" ).asInt() ).isEqualTo( open ) ;
        assertThat( left.at( "/1/id" ).asInt() ).isEqualTo( recent ) ;
    }

    @Test
    void anOperatorCanMakeOneRunFail() throws Exception {
        String path = "/Control/Tidy/FailNext" ;
        assertThat( call( GUEST, "POST", path, null ).status() ).isEqualTo( 401 ) ;
        assertThat( call( "ben", "POST", path, null ).status() ).isEqualTo( 403 ) ;
        assertThat( call( "asha", "POST", path, null ).status() ).isEqualTo( 200 ) ;

        assertThat( runTidy().at( "/result" ).asString() ).isEqualTo( "FAILURE" ) ;
        JsonNode status = mapper.readTree(
                Files.readString( Path.of( "target/aster-home/status/sample-app/tidy.json" ) ) ) ;
        assertThat( status.at( "/overall" ).asString() ).isEqualTo( "failed" ) ;
        assertThat( runTidy().at( "/result" ).asString() ).isEqualTo( "SUCCESS" ) ;
    }

    // Crash isn't tried here, since it would end the tests
    @Test
    void onlyAnOperatorCausesTrouble() throws Exception {
        for( String path : new String[]{ "/Control/Crash", "/Control/BecomeUnhealthy" } ) {
            assertThat( call( GUEST, "POST", path, null ).status() ).isEqualTo( 401 ) ;
            assertThat( call( "ben", "POST", path, null ).status() ).isEqualTo( 403 ) ;
        }
        assertThat( trouble.health().getStatus() ).isEqualTo( Status.UP ) ;
        assertThat( call( "asha", "POST", "/Control/BecomeUnhealthy", null ).status() ).isEqualTo( 200 ) ;
        assertThat( trouble.health().getStatus() ).isEqualTo( Status.DOWN ) ;
    }

    // ---------------- Helpers ------------------------------------------------

    private List<String> alertFiles() throws Exception {
        List<String> all = new ArrayList<>() ;
        try( var files = Files.list( Path.of( "target/aster-home/alerts/sample-app" ) ) ) {
            for( Path f : files.toList() ) all.add( Files.readString( f ) ) ;
        }
        return all ;
    }

    private int addNote( String user, String text ) throws Exception {
        Reply reply = call( user, "POST", NOTES, note( text ) ) ;
        assertThat( reply.status() ).isEqualTo( 200 ) ;
        return reply.data().at( "/id" ).asInt() ;
    }

    private String note( String text ) {
        return mapper.writeValueAsString( Map.of( "text", text ) ) ;
    }

    private void set( String name, String value ) throws Exception {
        assertThat( call( "asha", "PUT", "/NVPConfig/Notes/" + name,
                          "{\"value\":\"" + value + "\"}" ).status() ).isEqualTo( 200 ) ;
    }

    private JsonNode runTidy() throws Exception {
        long id = call( "asha", "POST", "/Job/tidy/Run", null ).data().asLong() ;
        for( int i = 0; i < 100; i++ ) {
            JsonNode run = call( "asha", "GET", "/Job/Run/" + id, null ).data() ;
            if( !run.at( "/result" ).asString().equals( "RUNNING" ) ) return run ;
            Thread.sleep( 50 ) ;
        }
        throw new AssertionError( "The run didn't end" ) ;
    }

    /** @param user GUEST, "asha", who is an operator, or "ben", who isn't */
    private Reply call( String user, String method, String path, String body ) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + path ) )
                .header( "Content-Type", "application/json" )
                .method( method, body == null ? HttpRequest.BodyPublishers.noBody()
                                              : HttpRequest.BodyPublishers.ofString( body ) ) ;
        if( user != null ) {
            b.header( "X-Aster-User-Id", user.equals( "asha" ) ? "1" : "2" )
             .header( "X-Aster-User", user )
             .header( "X-Aster-Roles", user.equals( "asha" ) ? "operator" : "" ) ;
        }
        HttpResponse<String> r = client.send( b.build(), HttpResponse.BodyHandlers.ofString() ) ;
        return new Reply( r.statusCode(), mapper.readTree( r.body() ) ) ;
    }
}
