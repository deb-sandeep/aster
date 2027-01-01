package com.sandy.aster.gateway;

import com.sandy.aster.gateway.dao.alert.Severity;
import com.sandy.aster.gateway.service.alert.AlertInbox;
import com.sandy.aster.gateway.service.alert.AlertMailer;
import com.sandy.aster.gateway.service.alert.AlertService;
import com.sandy.aster.gateway.service.alert.AlertService.AlertFilter;
import com.sandy.aster.gateway.service.alert.AlertService.Count;
import com.sandy.aster.gateway.service.alert.AlertWatcher;
import com.sandy.aster.gateway.service.mail.MailService;
import com.sandy.aster.gateway.service.mail.MailService.MailDetail;
import com.sandy.aster.gateway.service.mail.MailService.MailFilter;
import com.sandy.aster.gateway.service.mail.MailTransport;
import com.sandy.aster.gateway.service.registry.AppScanner;
import com.sandy.aster.gateway.service.session.GatewayUser;
import com.sandy.aster.gateway.service.status.HealthChecker;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** From what applications and jobs leave in their folders, to the page and the mail. */
@ActiveProfiles( "dev" )
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = { "aster.home=target/aster-home-alert", "aster.gateway.mail.to=a@example.com",
                                "aster.gateway.mail.public-url=https://aster.test/", "spring.mail.host=127.0.0.1",
                                "spring.mail.username=b@example.com", "spring.mail.password=x" } )
class AlertTest {

    private static final Path HOME = Path.of( "target/aster-home-alert" ) ;
    private static final Path INBOX = HOME.resolve( "alerts/demo" ) ;
    private static final String ADMIN = "operator" ;
    private static final GatewayUser ANN = new GatewayUser( 2, "ann", "Ann", true, false, Map.of() ) ;

    private static TestDb db ;
    private static TestApps apps ;
    private static HttpServer calmServer ;

    @DynamicPropertySource
    static void setUp( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_alert_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
        FileSystemUtils.deleteRecursively( HOME ) ;
        apps = new TestApps( HOME ) ;
        // Nothing listens there
        apps.release( "demo", "1", TestApps.manifest( "demo", FakeServers.freePort() ) ) ;
        int calmPort = FakeServers.freePort() ;
        calmServer = FakeServers.http( calmPort ) ;
        apps.release( "calm", "1", TestApps.manifest( "calm", calmPort ) ) ;
    }

    @AfterAll
    static void tearDown() throws Exception {
        calmServer.stop( 0 ) ;
        db.drop() ;
    }

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;
    @Autowired AppScanner scanner ;
    @Autowired HealthChecker health ;
    @Autowired AlertInbox inbox ;
    @Autowired AlertWatcher watcher ;
    @Autowired AlertMailer mailer ;
    @Autowired AlertService alerts ;
    @Autowired MailService mails ;
    // Nothing gets out
    @MockitoBean MailTransport transport ;

    private final HttpClient client = HttpClient.newHttpClient() ;
    private int files ;

    @BeforeEach
    void nothingHappened() throws Exception {
        db.execute( "DELETE FROM alert" ) ;
        FileSystemUtils.deleteRecursively( INBOX ) ;
        FileSystemUtils.deleteRecursively( HOME.resolve( "status" ) ) ;
        db.execute( "DELETE FROM mail" ) ;
        scanner.scan() ;
    }

    /** The latest first. */
    private List<MailDetail> mailed() {
        return mails.search( new MailFilter( null, null, null, null, null, null, null ), null, false, 0, 50 ).getContent().stream()
                .map( m -> mails.get( m.getId() ) ).toList() ;
    }

    // ---------------- Applications -------------------------------------------

    @Test
    void aProblemIsOneAlertFromItsBeginningToItsEnd() throws Exception {
        report( "raise", "disk", 300, "\"severity\":\"warning\",\"title\":\"Disk\\r\\nfull\",\"detail\":\"5 GB\",\"link\":\"main/disk\"" ) ;
        report( "raise", "disk", 200, "\"severity\":\"warning\",\"title\":\"Disk full\"" ) ;
        JsonNode one = list( "" ).at( "/alerts" ) ;
        assertThat( one ).hasSize( 1 ) ;
        assertThat( one.at( "/0/occurrences" ).asInt() ).isEqualTo( 2 ) ;
        assertThat( one.at( "/0/title" ).asString() ).isEqualTo( "Disk full" ) ;
        assertThat( one.at( "/0/appName" ).asString() ).isEqualTo( "demo" ) ;
        assertThat( one.at( "/0/resolvedAt" ).isNull() ).isTrue() ;

        report( "resolve", "disk", 100, "" ) ;
        report( "resolve", "never-raised", 100, "" ) ;
        assertThat( list( "" ).at( "/alerts/0/resolvedAt" ).isNull() ).isFalse() ;
        assertThat( list( "?open=true" ).at( "/alerts" ) ).isEmpty() ;

        // Again after its end: another one
        report( "raise", "disk", 50, "\"severity\":\"info\",\"title\":\"Disk\",\"link\":\"main/disk?a=1\"" ) ;
        assertThat( list( "" ).at( "/alerts" ) ).hasSize( 2 ) ;
        assertThat( list( "?severity=INFO" ).at( "/alerts/0/link" ).asString() ).isEqualTo( "/apps/demo/main/disk?a=1" ) ;
        assertThat( list( "?app=other" ).at( "/alerts" ) ).isEmpty() ;
        assertThat( filesLeft() ).isEmpty() ;
    }

    @Test
    void takingInTheSameFileTwiceChangesNothing() throws Exception {
        String event = event( "raise", "disk", Instant.now().minusSeconds( 9 ), "\"severity\":\"error\",\"title\":\"x\"" ) ;
        for( int i = 0; i < 2; i++ ) {
            TestApps.write( INBOX.resolve( i + ".json" ), event ) ;
            inbox.takeIn() ;
        }
        assertThat( list( "" ).at( "/alerts/0/occurrences" ).asInt() ).isEqualTo( 1 ) ;
    }

    @Test
    void whatIsNotValidIsPutAsideAndHoldsUpNothing() throws Exception {
        String title = "\"severity\":\"error\",\"title\":\"x\"" ;
        List<String> bad = List.of( "{", "[]", "null",
                event( "raise", "../x", Instant.now(), title ),
                event( "raise", "k", Instant.now(), "\"severity\":\"huge\",\"title\":\"x\"" ),
                event( "raise", "k", Instant.now(), "\"severity\":\"error\"" ),
                event( "raise", "k", Instant.now(), title + ",\"link\":\"https://evil.example\"" ),
                event( "raise", "k", Instant.now(), title + ",\"link\":\"main/../../other\"" ),
                "{\"event\":\"resolve\",\"key\":\"k\",\"at\":\"yesterday\"}" ) ;
        for( int i = 0; i < bad.size(); i++ ) TestApps.write( INBOX.resolve( "0" + i + ".json" ), bad.get( i ) ) ;
        TestApps.write( INBOX.resolve( "half.tmp" ), "{" ) ;
        report( "raise", "good", 5, title ) ;

        assertThat( list( "" ).at( "/alerts" ).valueStream().map( a -> a.at( "/title" ).asString() ) ).containsExactly( "x" ) ;
        assertThat( filesLeft() ).hasSize( bad.size() + 1 ).allMatch( f -> f.endsWith( ".json.bad" ) || f.equals( "half.tmp" ) ) ;
    }

    // ---------------- Jobs and servers ---------------------------------------

    @Test
    void aFailedJobIsReportedUntilItSucceeds() throws Exception {
        job( "failed", 300, null ) ;
        watcher.watch() ;
        watcher.watch() ;
        JsonNode alert = list( "?app=calm" ).at( "/alerts/0" ) ;
        assertThat( alert.at( "/title" ).asString() ).isEqualTo( "Job tidy failed" ) ;
        assertThat( alert.at( "/detail" ).asString() ).isEqualTo( "It went wrong" ) ;
        assertThat( alert.at( "/severity" ).asString() ).isEqualTo( "ERROR" ) ;
        assertThat( alert.at( "/occurrences" ).asInt() ).isEqualTo( 1 ) ;

        // While it runs again, nobody knows
        job( "running", 200, null ) ;
        watcher.watch() ;
        assertThat( list( "?app=calm&open=true" ).at( "/alerts" ) ).hasSize( 1 ) ;
        job( "failed", 200, null ) ;
        watcher.watch() ;
        assertThat( list( "?app=calm&open=true" ).at( "/alerts/0/occurrences" ).asInt() ).isEqualTo( 2 ) ;

        job( "ok", 100, null ) ;
        watcher.watch() ;
        assertThat( list( "?app=calm&open=true" ).at( "/alerts" ) ).isEmpty() ;
        assertThat( list( "?app=calm" ).at( "/alerts" ) ).hasSize( 1 ) ;
    }

    @Test
    void anOverdueJobIsAWarning() throws Exception {
        health.checkAll() ;
        job( "ok", 7200, Instant.now().minusSeconds( 3600 ) ) ;
        watcher.watch() ;
        watcher.watch() ;
        JsonNode alert = list( "?app=calm" ).at( "/alerts/0" ) ;
        assertThat( alert.at( "/title" ).asString() ).isEqualTo( "Job tidy is overdue" ) ;
        assertThat( alert.at( "/severity" ).asString() ).isEqualTo( "WARNING" ) ;
        assertThat( alert.at( "/occurrences" ).asInt() ).isEqualTo( 1 ) ;
    }

    @Test
    void aServerIsDownOnlyAfterAWhile() throws Exception {
        for( int i = 0; i < 5; i++ ) health.checkAll() ;
        watcher.watch() ;
        assertThat( list( "" ).at( "/alerts" ) ).isEmpty() ;

        for( int i = 0; i < 24; i++ ) health.checkAll() ;
        watcher.watch() ;
        watcher.watch() ;
        JsonNode found = list( "" ).at( "/alerts" ) ;
        assertThat( found ).hasSize( 1 ) ;
        assertThat( found.at( "/0/title" ).asString() ).isEqualTo( "The server is down" ) ;
        assertThat( found.at( "/0/severity" ).asString() ).isEqualTo( "CRITICAL" ) ;
        assertThat( found.at( "/0/occurrences" ).asInt() ).isEqualTo( 1 ) ;

        // An application that is gone isn't down
        Path current = apps.current( "demo" ) ;
        Files.delete( current ) ;
        try {
            scanner.scan() ;
            watcher.watch() ;
            assertThat( list( "?open=true" ).at( "/alerts" ) ).isEmpty() ;
        }
        finally {
            apps.switchTo( "demo", "1" ) ;
            scanner.scan() ;
        }
    }

    // ---------------- Users --------------------------------------------------

    @Test
    void readAndPinnedBelongToTheUser() throws Exception {
        report( "raise", "a", 30, "\"severity\":\"error\",\"title\":\"A\"" ) ;
        report( "raise", "b", 20, "\"severity\":\"info\",\"title\":\"B\"" ) ;
        assertThat( titles( "" ) ).containsExactly( "B", "A" ) ;
        long a = list( "?severity=ERROR" ).at( "/alerts/0/id" ).asLong() ;
        assertThat( count() ).isEqualTo( "2 true" ) ;

        put( "/Alert/" + a + "/Pinned/true" ) ;
        put( "/Alert/" + a + "/Read/true" ) ;
        assertThat( titles( "" ) ).containsExactly( "A", "B" ) ;
        assertThat( titles( "?unread=true" ) ).containsExactly( "B" ) ;
        assertThat( titles( "?pinned=true" ) ).containsExactly( "A" ) ;
        assertThat( count() ).isEqualTo( "1 false" ) ;
        GatewayUser other = new GatewayUser( 99, "bob", "Bob", true, false, Map.of() ) ;
        assertThat( alerts.count( other ) ).isEqualTo( new Count( 2, true ) ) ;

        // Worse than what was read
        report( "raise", "a", 10, "\"severity\":\"critical\",\"title\":\"A\"" ) ;
        assertThat( count() ).isEqualTo( "2 true" ) ;
        put( "/Alert/Read?upTo=" + a ) ;
        assertThat( titles( "?unread=true" ) ).containsExactly( "B" ) ;
        put( "/Alert/Read?upTo=" + Long.MAX_VALUE ) ;
        assertThat( count() ).isEqualTo( "0 false" ) ;
        put( "/Alert/" + a + "/Read/false" ) ;
        assertThat( count() ).isEqualTo( "1 true" ) ;
    }

    @Test
    void othersSeeOnlyWhatIsForTheirRole() throws Exception {
        report( "raise", "a", 30, "\"severity\":\"error\",\"title\":\"For admins\"" ) ;
        report( "raise", "b", 20, "\"severity\":\"error\",\"title\":\"For operators\",\"role\":\"operator\"" ) ;
        GatewayUser operator = new GatewayUser( 5, "o", "O", false, false, Map.of( "demo", Set.of( "operator" ) ) ) ;
        GatewayUser elsewhere = new GatewayUser( 6, "e", "E", false, false, Map.of( "other", Set.of( "operator" ) ) ) ;
        AlertFilter all = new AlertFilter( null, null, false, false, false ) ;
        assertThat( alerts.search( operator, all, 0, 50 ).getContent().stream().map( v -> v.alert().getTitle() ) )
                .containsExactly( "For operators" ) ;
        assertThat( alerts.search( elsewhere, all, 0, 50 ).getContent() ).isEmpty() ;
        assertThat( alerts.count( elsewhere ) ).isEqualTo( new Count( 0, false ) ) ;

        // Over HTTP, as a user without roles and as a guest
        long id = alerts.search( ANN, all, 0, 50 ).getContent().getLast().alert().getId() ;
        assertThat( send( "user", "PUT", "/Alert/" + id + "/Read/true" ).statusCode() ).isEqualTo( 404 ) ;
        assertThat( json( send( "user", "GET", "/Alert" ) ).at( "/data/alerts" ) ).isEmpty() ;
        assertThat( send( "guest", "GET", "/Alert" ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( send( "guest", "PUT", "/Alert/Read?upTo=9" ).statusCode() ).isEqualTo( 401 ) ;
        HttpResponse<String> count = send( "guest", "GET", "/Alert/Count" ) ;
        assertThat( count.statusCode() ).isEqualTo( 200 ) ;
        assertThat( json( count ).at( "/data" ).isNull() ).isTrue() ;
    }

    @Test
    void oldOnesAreDeletedUnlessPinned() throws Exception {
        report( "raise", "a", 30, "\"severity\":\"error\",\"title\":\"A\"" ) ;
        report( "raise", "b", 20, "\"severity\":\"error\",\"title\":\"B\"" ) ;
        report( "raise", "c", 10, "\"severity\":\"error\",\"title\":\"C\"" ) ;
        put( "/Alert/" + list( "" ).at( "/alerts/2/id" ).asLong() + "/Pinned/true" ) ;
        db.execute( "UPDATE alert SET last_at = '2020-01-01' WHERE alert_key <> 'c'" ) ;
        alerts.deleteOld() ;
        assertThat( titles( "" ) ).containsExactly( "A", "C" ) ;
    }

    // ---------------- Mails --------------------------------------------------

    @Test
    void errorsAreMailedAtOnceAndWarningsOnceADay() throws Exception {
        report( "raise", "w", 40, "\"severity\":\"warning\",\"title\":\"Careful\",\"detail\":\"secret\"" ) ;
        report( "raise", "i", 30, "\"severity\":\"info\",\"title\":\"By the way\"" ) ;
        report( "raise", "e", 20, "\"severity\":\"error\",\"title\":\"Broken\",\"detail\":\"secret\"" ) ;
        mailer.sendUrgent() ;
        mailer.sendUrgent() ;
        assertThat( mailed() ).hasSize( 1 ) ;
        MailDetail mail = mailed().getFirst() ;
        assertThat( mail.mail().getSubject() ).isEqualTo( "[Aster] demo: Broken" ) ;
        assertThat( mail.text() ).contains( "ERROR  demo: Broken", "https://aster.test/alerts" ).doesNotContain( "secret", "Careful" ) ;

        mailer.sendSummary() ;
        mailer.sendSummary() ;
        assertThat( mailed() ).hasSize( 2 ) ;
        assertThat( mailed().getFirst().mail().getSubject() ).isEqualTo( "[Aster] Daily summary, 1 warning" ) ;
        assertThat( mailed().getFirst().text() ).contains( "Careful" ).doesNotContain( "By the way", "Broken", "secret" ) ;
    }

    @Test
    void aProblemThatComesAndGoesIsMailedOnceAnHour() throws Exception {
        report( "raise", "e", 40, "\"severity\":\"error\",\"title\":\"Flaky\"" ) ;
        mailer.sendUrgent() ;
        report( "resolve", "e", 30, "" ) ;
        report( "raise", "e", 20, "\"severity\":\"error\",\"title\":\"Flaky\"" ) ;
        mailer.sendUrgent() ;
        assertThat( mailed() ).hasSize( 1 ) ;
        db.execute( "UPDATE alert SET mailed_at = '2020-01-01' WHERE mailed_at IS NOT NULL" ) ;
        mailer.sendUrgent() ;
        assertThat( mailed() ).hasSize( 2 ) ;
    }

    @Test
    void thatMailsDoNotGetOutIsAnAlertButNoMail() throws Exception {
        report( "raise", "e", 20, "\"severity\":\"critical\",\"title\":\"Broken\"" ) ;
        mailer.sendUrgent() ;
        db.execute( "UPDATE mail SET state = 'FAILED'" ) ;
        watcher.watch() ;
        watcher.watch() ;
        JsonNode alert = list( "?app=gateway" ).at( "/alerts" ) ;
        assertThat( alert ).hasSize( 1 ) ;
        assertThat( alert.at( "/0/title" ).asString() ).isEqualTo( "Mails can't be sent" ) ;
        mailer.sendUrgent() ;
        assertThat( mailed() ).hasSize( 1 ) ;

        db.execute( "DELETE FROM mail" ) ;
        watcher.watch() ;
        assertThat( list( "?app=gateway&open=true" ).at( "/alerts" ) ).isEmpty() ;
    }

    // ---------------- Helpers ------------------------------------------------

    private void report( String event, String key, long secondsAgo, String fields ) throws Exception {
        TestApps.write( INBOX.resolve( "%05d.json".formatted( ++files + 1000 ) ),
                        event( event, key, Instant.now().minusSeconds( secondsAgo ), fields ) ) ;
        inbox.takeIn() ;
    }

    private String event( String event, String key, Instant at, String fields ) {
        return "{\"event\":\"" + event + "\",\"key\":\"" + key + "\",\"at\":\"" + at + "\"" +
               ( fields.isEmpty() ? "" : "," + fields ) + "}" ;
    }

    private void job( String overall, long secondsAgo, Instant next ) throws Exception {
        apps.status( "calm", "tidy", """
                { "job": "tidy", "overall": "%s", "headline": "It went wrong",
                  "last_run": { "start": "%s", "end": null }, "next_scheduled": %s }
                """.formatted( overall, Instant.now().minusSeconds( secondsAgo ),
                                 next == null ? "null" : "\"" + next + "\"" ) ) ;
    }

    private List<String> filesLeft() throws Exception {
        try( var left = Files.list( INBOX ) ) {
            return left.map( f -> f.getFileName().toString() ).toList() ;
        }
    }

    private JsonNode list( String query ) throws Exception {
        return json( send( ADMIN, "GET", "/Alert" + query ) ).at( "/data" ) ;
    }

    private List<String> titles( String query ) throws Exception {
        return list( query ).at( "/alerts" ).valueStream().map( a -> a.at( "/title" ).asString() ).toList() ;
    }

    private String count() throws Exception {
        JsonNode c = json( send( ADMIN, "GET", "/Alert/Count" ) ).at( "/data" ) ;
        return c.at( "/unread" ).asInt() + " " + c.at( "/urgent" ).asBoolean() ;
    }

    private void put( String path ) throws Exception {
        assertThat( send( ADMIN, "PUT", path ).statusCode() ).isEqualTo( 200 ) ;
    }

    private JsonNode json( HttpResponse<String> r ) {
        return mapper.readTree( r.body() ) ;
    }

    private HttpResponse<String> send( String user, String method, String path ) throws Exception {
        String root = "http://127.0.0.1:" + port ;
        return client.send( HttpRequest.newBuilder( URI.create( root + "/api/gateway" + path ) )
                                       .header( "Cookie", "ASTER_SESSION=" + user ).header( "Origin", root )
                                       .method( method, HttpRequest.BodyPublishers.noBody() ).build(),
                            HttpResponse.BodyHandlers.ofString() ) ;
    }
}
