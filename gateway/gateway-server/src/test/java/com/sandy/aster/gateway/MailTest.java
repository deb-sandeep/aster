package com.sandy.aster.gateway;

import com.sandy.aster.gateway.service.mail.MailDispatcher;
import com.sandy.aster.gateway.service.mail.MailInbox;
import com.sandy.aster.gateway.service.mail.MailService;
import com.sandy.aster.gateway.service.mail.MailTransport;
import com.sandy.aster.gateway.service.mail.MailTransport.RefusedException;
import jakarta.mail.internet.MimeMessage;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;

/** From an application or another system, through the queue, to the pages of an admin. */
@ActiveProfiles( "dev" )
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = { "aster.home=target/aster-home-mail", "aster.gateway.mail.to=to@example.com",
                                "aster.gateway.mail.public-url=https://aster.test/", "spring.mail.host=smtp.example.com",
                                "spring.mail.username=from@example.com", "spring.mail.password=old-secret" } )
class MailTest {

    private static final Path HOME = Path.of( "target/aster-home-mail" ) ;
    private static final Path INBOX = HOME.resolve( "mail/demo" ) ;
    private static final String ADMIN = "operator" ;
    private static final byte[] PNG = { (byte)0x89, 'P', 'N', 'G' } ;
    private static final String SETTINGS = """
            { "enabled": true, "host": "%s", "port": 587, "security": "STARTTLS", "username": "from@example.com",
              "password": %s, "fromName": "Aster", "recipient": "to@example.com", "publicUrl": "https://aster.test/",
              "alertsEnabled": true, "keepDays": 365 }""" ;

    private static TestDb db ;

    @DynamicPropertySource
    static void setUp( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_mail_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
        FileSystemUtils.deleteRecursively( HOME ) ;
    }

    @AfterAll
    static void tearDown() throws Exception {
        db.drop() ;
    }

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;
    @Autowired MailInbox inbox ;
    @Autowired MailDispatcher dispatcher ;
    @Autowired MailService mails ;
    @MockitoBean MailTransport transport ;

    private final HttpClient client = HttpClient.newHttpClient() ;
    private int names ;

    @BeforeEach
    void empty() throws Exception {
        db.execute( "DELETE FROM mail" ) ;
        FileSystemUtils.deleteRecursively( INBOX ) ;
        FileSystemUtils.deleteRecursively( HOME.resolve( "data" ) ) ;
        doNothing().when( transport ).send( any(), any() ) ;
        ReflectionTestUtils.setField( dispatcher, "notBefore", Instant.EPOCH ) ;
        // What a test before this one may have changed
        assertThat( send( "PUT", "/Admin/Mail/Settings", SETTINGS.formatted( "smtp.example.com", "\"old-secret\"" ) ).statusCode() )
                .isEqualTo( 200 ) ;
    }

    // ---------------- Applications -------------------------------------------

    @Test
    void aMailOfAnApplicationIsSentOnce() throws Exception {
        ByteArrayOutputStream sent = new ByteArrayOutputStream() ;
        doAnswer( call -> { call.<MimeMessage>getArgument( 1 ).writeTo( sent ) ; return null ; } ).when( transport ).send( any(), any() ) ;
        leave( "report/1", "\"html\":\"<b>Hi</b><img src='cid:c.png'>\",\"inline\":[\"c.png\"],\"attachments\":[\"r.txt\"],\"link\":\"main/r\"" ) ;
        leave( "report/1", "\"text\":\"again\"" ) ;
        inbox.takeIn() ;
        assertThat( INBOX ).isEmptyDirectory() ;
        dispatcher.sendQueued() ;
        dispatcher.sendQueued() ;

        JsonNode page = list( "" ) ;
        assertThat( page.at( "/totalMails" ).asInt() ).isEqualTo( 1 ) ;
        JsonNode mail = page.at( "/mails/0" ) ;
        assertThat( List.of( "state", "sender", "senderKind", "recipient" ).stream().map( f -> mail.path( f ).asString() ) )
                .containsExactly( "SENT", "demo", "APP", "to@example.com" ) ;
        MimeMessage message = new MimeMessage( null, new ByteArrayInputStream( sent.toByteArray() ) ) ;
        assertThat( message.getSubject() ).isEqualTo( "Bericht für Dich" ) ;

        long id = mail.path( "id" ).asLong() ;
        JsonNode detail = data( send( "GET", "/Admin/Mail/" + id, null ) ) ;
        assertThat( detail.path( "text" ).asString() ).startsWith( "Hi" ).contains( "https://aster.test/apps/demo/main/r" ) ;
        assertThat( detail.at( "/attachments" ) ).hasSize( 1 ) ;
        HttpResponse<String> html = send( "GET", "/Admin/Mail/" + id + "/Html", null ) ;
        assertThat( html.body() ).contains( "<b>Hi</b>", "data:image/png;base64,iVBORw==" ).doesNotContain( "cid:" ) ;
        assertThat( html.headers().allValues( "Content-Security-Policy" ).toString() ).contains( "sandbox", "default-src 'none'" ) ;
        HttpResponse<String> file = send( "GET", "/Admin/Mail/" + id + "/Attachment/0", null ) ;
        assertThat( file.body() ).isEqualTo( "report" ) ;
        assertThat( file.headers().firstValue( "Content-Disposition" ).orElse( "" ) ).startsWith( "attachment" ) ;
        assertThat( send( "GET", "/Admin/Mail/" + id + "/Attachment/1", null ).statusCode() ).isEqualTo( 404 ) ;
    }

    @Test
    void whatIsNotValidIsPutAside() throws Exception {
        leave( "a", "\"text\":\"x\",\"attachments\":[\"../../secret\"]" ) ;
        leave( "b", "\"text\":\"x\",\"link\":\"https://evil.example\"" ) ;
        leave( "c", "\"text\":\"\"" ) ;
        Path link = leave( "d", "\"text\":\"x\",\"attachments\":[\"link.txt\"]" ) ;
        Files.createSymbolicLink( link.resolve( "link.txt" ), link.resolve( "r.txt" ).toAbsolutePath() ) ;
        leave( "good", "\"text\":\"x\"" ) ;
        inbox.takeIn() ;
        assertThat( list( "" ).at( "/totalMails" ).asInt() ).isEqualTo( 1 ) ;
        try( var left = Files.list( INBOX ) ) {
            assertThat( left.map( Path::toString ) ).hasSize( 4 ).allMatch( f -> f.endsWith( ".mail.bad" ) ) ;
        }
    }

    // ---------------- Other systems ------------------------------------------

    @Test
    void anotherSystemNeedsAKey() throws Exception {
        String key = data( send( "POST", "/Admin/Mail/Key", "{\"name\":\"nas\"}" ) ).path( "key" ).asString() ;
        assertThat( db.dump( "mail_key" ) ).contains( "nas" ).doesNotContain( key ) ;
        assertThat( post( null, "subject", "S", "text", "T" ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( post( "wrong", "subject", "S", "text", "T" ).statusCode() ).isEqualTo( 401 ) ;

        HttpResponse<String> ok = post( key, "subject", "Prüfung", "html", "<p>ä</p>", "id", "1" ) ;
        assertThat( ok.statusCode() ).isEqualTo( 202 ) ;
        assertThat( data( ok ).path( "state" ).asString() ).isEqualTo( "QUEUED" ) ;
        assertThat( data( post( key, "subject", "Prüfung", "text", "x", "id", "1" ) ).path( "id" ) ).isEqualTo( data( ok ).path( "id" ) ) ;
        assertThat( list( "?sender=nas&text=fung" ).at( "/mails/0/subject" ).asString() ).isEqualTo( "Prüfung" ) ;
        assertThat( post( key, "subject", "S" ).statusCode() ).isEqualTo( 400 ) ;
        assertThat( post( key, "text", "T" ).statusCode() ).isEqualTo( 400 ) ;
        assertThat( post( key, "subject", "S", "text", "T", "attachment", "x".repeat( 15 * 1024 * 1024 ) ).statusCode() ).isEqualTo( 413 ) ;
        assertThat( post( key, "subject", "S", "text", "T", "attachment", "x".repeat( 19 * 1024 * 1024 ) ).statusCode() ).isEqualTo( 413 ) ;

        // The key is only for this
        assertThat( request( "GET", "/Admin/Mail", null, "guest", key ).statusCode() ).isEqualTo( 401 ) ;
        db.execute( "UPDATE mail SET created_at = '2020-01-01'" ) ;
        for( int i = 0; i < 30; i++ ) assertThat( post( key, "subject", "S", "text", "T" ).statusCode() ).isEqualTo( 202 ) ;
        assertThat( post( key, "subject", "S", "text", "T" ).statusCode() ).isEqualTo( 429 ) ;

        long id = data( send( "GET", "/Admin/Mail/Key", null ) ).at( "/0/id" ).asLong() ;
        assertThat( send( "DELETE", "/Admin/Mail/Key/" + id, null ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( post( key, "subject", "S", "text", "T" ).statusCode() ).isEqualTo( 401 ) ;
    }

    // ---------------- Sending ------------------------------------------------

    @Test
    void aMailIsTriedAgainUntilItIsRefusedForGood() throws Exception {
        leave( "a", "\"text\":\"x\"" ) ;
        inbox.takeIn() ;
        doThrow( new RefusedException( "Not reachable", false, null ) ).when( transport ).send( any(), any() ) ;
        dispatcher.sendQueued() ;
        dispatcher.sendQueued() ;
        JsonNode mail = list( "" ).at( "/mails/0" ) ;
        assertThat( mail.path( "state" ).asString() ).isEqualTo( "QUEUED" ) ;
        assertThat( mail.path( "attempts" ).asInt() ).isEqualTo( 1 ) ;
        assertThat( mail.path( "lastError" ).asString() ).isEqualTo( "Not reachable" ) ;

        doThrow( new RefusedException( "No such address", true, null ) ).when( transport ).send( any(), any() ) ;
        dispatcher.retryNow() ;
        dispatcher.sendQueued() ;
        assertThat( list( "?state=FAILED" ).at( "/mails/0/lastError" ).asString() ).isEqualTo( "No such address" ) ;
        for( String sort : List.of( "TIME", "SENDER", "SUBJECT", "SIZE", "STATE" ) ) {
            JsonNode up = list( "?sort=" + sort ), down = list( "?descending=true&sort=" + sort ) ;
            assertThat( up.at( "/totalMails" ).asInt() ).as( sort ).isPositive().isEqualTo( down.at( "/totalMails" ).asInt() ) ;
        }
        assertThat( list( "?state=SENT,QUEUED,SENDING,FAILED&minBytes=0" ).at( "/totalMails" ).asInt() ).isPositive() ;
        assertThat( list( "?minBytes=99999999" ).at( "/totalMails" ).asInt() ).isZero() ;
        assertThat( mails.getTrouble() ).isNotNull() ;
    }

    @Test
    void whatWaitedTooLongIsGivenUp() throws Exception {
        leave( "a", "\"text\":\"x\"" ) ;
        inbox.takeIn() ;
        db.execute( "UPDATE mail SET created_at = '2020-01-01'" ) ;
        // Failed first. The next time it is older than mails are kept
        mails.cleanUp() ;
        assertThat( db.value( "SELECT COUNT(*) FROM mail" ) ).isEqualTo( "0" ) ;
        assertThat( emls() ).isEmpty() ;
    }

    // ---------------- Admins -------------------------------------------------

    @Test
    void mailsCanBeSentAgainDownloadedAndDeleted() throws Exception {
        leave( "a", "\"text\":\"x\"" ) ;
        leave( "b", "\"text\":\"y\"" ) ;
        inbox.takeIn() ;
        dispatcher.sendQueued() ;
        long a = list( "" ).at( "/mails/1/id" ).asLong() ;
        long b = list( "" ).at( "/mails/0/id" ).asLong() ;

        assertThat( send( "POST", "/Admin/Mail/Resend", ids( a ) ).statusCode() ).isEqualTo( 200 ) ;
        dispatcher.sendQueued() ;
        JsonNode copy = list( "" ).at( "/mails/0" ) ;
        assertThat( copy.path( "resendOf" ).asLong() ).isEqualTo( a ) ;
        assertThat( copy.path( "state" ).asString() ).isEqualTo( "SENT" ) ;

        assertThat( send( "GET", "/Admin/Mail/Download?ids=" + a, null ).body() ).contains( "Subject:" ) ;
        HttpResponse<byte[]> zip = client.send( builder( "GET", "/Admin/Mail/Download?ids=" + a + "," + b, null, ADMIN, null ).build(),
                                                HttpResponse.BodyHandlers.ofByteArray() ) ;
        List<String> entries = new ArrayList<>() ;
        try( ZipInputStream in = new ZipInputStream( new ByteArrayInputStream( zip.body() ) ) ) {
            for( var e = in.getNextEntry(); e != null; e = in.getNextEntry() ) entries.add( e.getName() ) ;
        }
        assertThat( entries ).hasSize( 2 ).allMatch( n -> n.endsWith( "Bericht für Dich.eml" ) ) ;

        db.execute( "UPDATE mail SET state = 'SENDING' WHERE id = " + b ) ;
        assertThat( send( "POST", "/Admin/Mail/Delete", ids( a, b ) ).statusCode() ).isEqualTo( 409 ) ;
        db.execute( "UPDATE mail SET state = 'SENT' WHERE id = " + b ) ;
        assertThat( send( "POST", "/Admin/Mail/Delete", ids( a, b ) ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( send( "GET", "/Admin/Mail/" + a, null ).statusCode() ).isEqualTo( 404 ) ;
        assertThat( emls() ).hasSize( 1 ) ;
        assertThat( db.dump( "audit_log" ) ).contains( "MAIL_DELETED|mail " + a, "MAIL_RESENT|mail " + a, "Bericht für Dich" ) ;
        for( String user : List.of( "user", "guest" ) ) {
            assertThat( request( "GET", "/Admin/Mail", null, user, null ).statusCode() ).isIn( 401, 403 ) ;
            assertThat( request( "POST", "/Admin/Mail/Delete", ids( b ), user, null ).statusCode() ).isIn( 401, 403 ) ;
        }
    }

    @Test
    void thePasswordStaysOnTheServer() throws Exception {
        HttpResponse<String> settings = send( "GET", "/Admin/Mail/Settings", null ) ;
        assertThat( settings.body() ).doesNotContain( "old-secret" ) ;
        assertThat( data( settings ).path( "passwordSet" ).asBoolean() ).isTrue() ;
        assertThat( db.dump( "mail_setting" ) ).doesNotContain( "old-secret" ) ;
        assertThat( PosixFilePermissions.toString( Files.getPosixFilePermissions( HOME.resolve( "config/gateway/mail.key" ) ) ) )
                .isEqualTo( "rw-------" ) ;

        // Kept for the same server, and not sent to another one
        assertThat( send( "PUT", "/Admin/Mail/Settings", SETTINGS.formatted( "smtp.example.com", "null" ) ).statusCode() ).isEqualTo( 200 ) ;
        String elsewhere = SETTINGS.formatted( "evil.example.com", "null" ) ;
        assertThat( send( "PUT", "/Admin/Mail/Settings", elsewhere ).statusCode() ).isEqualTo( 400 ) ;
        assertThat( send( "POST", "/Admin/Mail/Settings/Test", elsewhere ).statusCode() ).isEqualTo( 400 ) ;
        doThrow( new RefusedException( "Wrong password", false, null ) ).when( transport ).send( any(), any() ) ;
        HttpResponse<String> test = send( "POST", "/Admin/Mail/Settings/Test", SETTINGS.formatted( "smtp.example.com", "null" ) ) ;
        assertThat( test.statusCode() ).isEqualTo( 409 ) ;
        assertThat( test.body() ).contains( "Wrong password" ) ;
    }

    // ---------------- Helpers ------------------------------------------------

    private Path leave( String id, String fields ) throws Exception {
        Path folder = INBOX.resolve( "%05d.mail".formatted( ++names ) ) ;
        Files.createDirectories( folder ) ;
        Files.write( folder.resolve( "c.png" ), PNG ) ;
        Files.writeString( folder.resolve( "r.txt" ), "report" ) ;
        // Last, since the inbox looks by itself too
        Files.writeString( folder.resolve( "mail.json" ),
                "{\"id\":\"" + id + "\",\"subject\":\"Bericht für Dich\"," + fields + ",\"at\":\"" + Instant.now() + "\"}" ) ;
        return folder ;
    }

    private List<Path> emls() throws Exception {
        try( var all = Files.walk( HOME.resolve( "data/gateway/mail" ) ) ) {
            return all.filter( f -> f.toString().endsWith( ".eml" ) ).toList() ;
        }
    }

    private String ids( long... ids ) {
        return mapper.writeValueAsString( java.util.Map.of( "ids", ids ) ) ;
    }

    private JsonNode list( String query ) throws Exception {
        return data( send( "GET", "/Admin/Mail" + query, null ) ) ;
    }

    private JsonNode data( HttpResponse<String> r ) {
        return mapper.readTree( r.body() ).path( "data" ) ;
    }

    private HttpResponse<String> send( String method, String path, String json ) throws Exception {
        return request( method, path, json, ADMIN, null ) ;
    }

    private HttpResponse<String> request( String method, String path, String json, String user, String key ) throws Exception {
        return client.send( builder( method, path, json, user, key ).build(), HttpResponse.BodyHandlers.ofString() ) ;
    }

    private HttpRequest.Builder builder( String method, String path, String json, String user, String key ) {
        String root = "http://127.0.0.1:" + port ;
        HttpRequest.Builder b = HttpRequest.newBuilder( URI.create( root + "/api/gateway" + path ) )
                .header( "Cookie", "ASTER_SESSION=" + user ).header( "Origin", root ).header( "Content-Type", "application/json" )
                .method( method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString( json ) ) ;
        if( key != null ) b.header( "Authorization", "Bearer " + key ) ;
        return b ;
    }

    /** As curl does: no cookie and no origin. */
    private HttpResponse<String> post( String key, String... fields ) throws Exception {
        StringBuilder body = new StringBuilder() ;
        for( int i = 0; i < fields.length; i += 2 ) {
            body.append( "--XX\r\nContent-Disposition: form-data; name=\"" ).append( fields[ i ] ).append( '"' ) ;
            if( fields[ i ].equals( "attachment" ) ) body.append( "; filename=\"a.txt\"" ) ;
            body.append( "\r\n\r\n" ).append( fields[ i + 1 ] ).append( "\r\n" ) ;
        }
        HttpRequest.Builder b = HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + "/api/gateway/Mail" ) )
                .header( "Content-Type", "multipart/form-data; boundary=XX" )
                .POST( HttpRequest.BodyPublishers.ofString( body + "--XX--\r\n", StandardCharsets.UTF_8 ) ) ;
        if( key != null ) b.header( "Authorization", "Bearer " + key ) ;
        return client.send( b.build(), HttpResponse.BodyHandlers.ofString() ) ;
    }
}
