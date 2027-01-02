package com.sandy.aster.gateway;

import com.sandy.aster.gateway.service.control.AppSupervisor;
import com.sandy.aster.gateway.service.registry.AppScanner;
import com.sandy.aster.gateway.service.status.HealthChecker;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.net.http.WebSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static com.sandy.aster.gateway.TestApps.manifest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The whole gateway, in front of stand-ins for applications. */
@ActiveProfiles( "dev" )
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = "aster.home=target/aster-home" )
class GatewayServerTest {

    private static final Path HOME = Path.of( "target/aster-home" ) ;
    private static final String GUEST = "guest" ;

    private static TestDb db ;
    private static TestApps apps ;
    private static HttpServer appServer ;
    private static ServerSocket liveServer ;

    @DynamicPropertySource
    static void setUp( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_gateway_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;

        FileSystemUtils.deleteRecursively( HOME.resolve( "apps" ) ) ;
        FileSystemUtils.deleteRecursively( HOME.resolve( "status" ) ) ;
        apps = new TestApps( HOME ) ;
        int appPort = FakeServers.freePort() ;
        appServer = FakeServers.http( appPort ) ;
        apps.release( "demo", "1", manifest( "demo", appPort ) ) ;
        int livePort = FakeServers.freePort() ;
        liveServer = FakeServers.webSocket( livePort ) ;
        apps.release( "live", "1", manifest( "live", livePort ) ) ;
        apps.release( "dead", "1", manifest( "dead", FakeServers.freePort() ) ) ;
        TestApps.write( HOME.resolve( "apps/gateway/current/ui/home/index.html" ), "<p>launchpad</p>" ) ;
    }

    @AfterAll
    static void tearDown() throws Exception {
        appServer.stop( 0 ) ;
        liveServer.close() ;
        db.drop() ;
    }

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;
    @Autowired AppScanner scanner ;
    @Autowired HealthChecker health ;
    @Autowired AppSupervisor supervisor ;

    private final HttpClient client = HttpClient.newHttpClient() ;

    // ---------------- Calls to applications ----------------------------------

    @ParameterizedTest
    @CsvSource( { "guest,    /Open/x,    200", "guest, /Login/x, 401", "guest,    /Other, 401",
                  "user,     /Login/x,   200", "user,  /Other,   403",
                  "operator, /Other,     200", "operator, /Open/Teapot, 418",
                  "operator, /actuator/health, 404", "operator, /actuator, 404" } )
    void accessIsEnforced( String user, String path, int status ) throws Exception {
        assertThat( get( user, "/api/demo" + path ).statusCode() ).isEqualTo( status ) ;
    }

    @Test
    void theRequestArrivesAsItWasSent() throws Exception {
        HttpResponse<String> r = send( GUEST, "PUT", "/api/demo/Open/a%20b%25/?q=x%20y&z=%2F", "12345" ) ;
        assertThat( r.body() ).startsWith( "PUT /Open/a%20b%25/?q=x%20y&z=%2F\nbytes 5\n" ) ;
    }

    @Test
    void applicationsLearnHowCaddyWasAsked() throws Exception {
        HttpResponse<String> r = get( null, "/api/demo/Open/x", "X-Forwarded-For", "192.0.2.7", "X-Forwarded-Proto", "https" ) ;
        assertThat( r.body() ).contains( "x-forwarded-for=192.0.2.7\n", "x-forwarded-proto=https\n" ) ;
    }

    @Test
    void headersCanNotBeForged() throws Exception {
        String[] forged = { "X-Aster-User", "root", "x-aster-roles", "operator", "X-ASTER-USER-ID", "1",
                            "X-Aster-Request-Id", "mine", "X-Aster-Other", "x", "Cookie", "a=b" } ;
        HttpResponse<String> guest = get( null, "/api/demo/Open/x", forged ) ;
        assertThat( guest.body() ).doesNotContain( "root", "operator", "x-aster-user", "mine", "x-aster-other" )
                                  .contains( "cookie=a=b" ) ;
        assertThat( get( null, "/api/demo/Other", forged ).statusCode() ).isEqualTo( 401 ) ;

        forged[ 11 ] = "a=b; ASTER_SESSION=operator; c=d" ;
        HttpResponse<String> operator = get( null, "/api/demo/Other", forged ) ;
        assertThat( operator.body() ).contains( "x-aster-user=operator\n", "x-aster-roles=operator\n",
                                                "x-aster-user-id=2\n", "cookie=a=b; c=d\n" ) ;

        List<String> ids = operator.headers().allValues( "X-Aster-Request-Id" ) ;
        assertThat( ids ).hasSize( 1 ) ;
        assertThat( operator.body() ).contains( "x-aster-request-id=" + ids.getFirst() + "\n" ) ;
    }

    @ParameterizedTest
    @ValueSource( strings = { "/api/demo/Open/../Other", "/api/demo/Open/%2e%2e/Other", "/api/demo/Open/..;/Other",
                              "/api/demo/Open;x/a", "/api/demo//Other", "/api/demo/Open/..%2fOther", "/api/demo/Open/..\\Other",
                              "/apps/demo/main/../inner/", "/api/gateway/Launchpad/../Job", "//api/demo/Open" } )
    void oddPathsAreRefused( String path ) throws Exception {
        assertThat( rawStatus( path ) ).isEqualTo( "400" ) ;
    }

    @Test
    void anApplicationThatIsDownOrUnknownIsReported() throws Exception {
        HttpResponse<String> down = get( GUEST, "/api/dead/Open/x" ) ;
        assertThat( down.statusCode() ).isEqualTo( 503 ) ;
        assertThat( json( down ).at( "/executionResult/message" ).asString() ).isEqualTo( "The application is down" ) ;
        assertThat( json( down ).at( "/executionResult/errorId" ).asString() )
                .isEqualTo( down.headers().firstValue( "X-Aster-Request-Id" ).orElseThrow() ) ;

        assertThat( get( GUEST, "/api/nobody/Open/x" ).statusCode() ).isEqualTo( 404 ) ;
        HttpResponse<String> refused = get( GUEST, "/api/demo/Other" ) ;
        assertThat( json( refused ).at( "/executionResult/message" ).asString() ).isEqualTo( "Please log in" ) ;
    }

    @Test
    void eventsArriveOneByOne() throws Exception {
        long start = System.nanoTime() ;
        HttpResponse<InputStream> r = client.send( request( GUEST, "/api/demo/Open/Events" ).build(),
                                                   BodyHandlers.ofInputStream() ) ;
        byte[] first = r.body().readNBytes( 7 ) ;
        long firstMs = ( System.nanoTime() - start ) / 1_000_000 ;
        r.body().readAllBytes() ;
        long allMs = ( System.nanoTime() - start ) / 1_000_000 ;
        assertThat( new String( first ) ).isEqualTo( "data: 1" ) ;
        assertThat( allMs - firstMs ).isGreaterThan( 700 ) ;
    }

    @Test
    void largeUploadsAreStreamed() throws Exception {
        byte[] chunk = new byte[ 1024 * 1024 ] ;
        HttpRequest upload = request( GUEST, "/api/demo/Open/Upload" )
                .POST( BodyPublishers.ofByteArrays( () -> java.util.Collections.nCopies( 300, chunk ).iterator() ) )
                .build() ;
        assertThat( client.send( upload, BodyHandlers.ofString() ).body() ).contains( "bytes 314572800\n" ) ;
    }

    /** The gateway reads such forms for its own mail API. Those of applications are none of its business. */
    @Test
    void formsWithFilesArriveWhole() throws Exception {
        byte[] file = new byte[ 3_000_000 ] ;
        ByteArrayOutputStream form = new ByteArrayOutputStream() ;
        form.writeBytes( "--XX\r\nContent-Disposition: form-data; name=\"audio\"; filename=\"a\"\r\n\r\n".getBytes() ) ;
        form.writeBytes( file ) ;
        form.writeBytes( "\r\n--XX--\r\n".getBytes() ) ;
        HttpResponse<String> r = client.send( HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + "/api/demo/Open/x" ) )
                .header( "Content-Type", "multipart/form-data; boundary=XX" )
                .POST( HttpRequest.BodyPublishers.ofByteArray( form.toByteArray() ) ).build(), HttpResponse.BodyHandlers.ofString() ) ;
        assertThat( r.body() ).contains( "bytes " + form.size() + "\n", "boundary=XX" ) ;
    }

    @Test
    void webSocketsPassThrough() throws Exception {
        BlockingQueue<String> messages = new LinkedBlockingQueue<>() ;
        WebSocket ws = connect( "/api/live/Open/Feed?a=1", "http://127.0.0.1:" + port, messages ) ;
        assertThat( messages.poll( 5, TimeUnit.SECONDS ) ).isEqualTo( "GET /Open/Feed?a=1 user=" ) ;
        ws.sendText( "hi", true ).join() ;
        assertThat( messages.poll( 5, TimeUnit.SECONDS ) ).isEqualTo( "echo" ) ;
        ws.abort() ;

        assertThatThrownBy( () -> connect( "/api/live/Open/Feed", "http://evil.example", messages ) )
                .isInstanceOf( CompletionException.class ) ;
        assertThatThrownBy( () -> connect( "/api/live/Other", "http://127.0.0.1:" + port, messages ) )
                .isInstanceOf( CompletionException.class ) ;
        assertThatThrownBy( () -> connect( "/api/dead/Open/Feed", "http://127.0.0.1:" + port, messages ) )
                .isInstanceOf( CompletionException.class ) ;
    }

    /** As in production, where Caddy takes the HTTPS connections and calls the gateway with HTTP. */
    @Test
    void webSocketsPassThroughBehindHttps() throws Exception {
        BlockingQueue<String> messages = new LinkedBlockingQueue<>() ;
        WebSocket ws = connect( "/api/live/Open/Feed", "https://127.0.0.1:" + port, messages,
                                "X-Forwarded-Proto", "https", "Cookie", "ASTER_SESSION=operator" ) ;
        assertThat( messages.poll( 5, TimeUnit.SECONDS ) ).isEqualTo( "GET /Open/Feed user=operator" ) ;
        ws.abort() ;

        for( String origin : new String[]{ "https://evil.example", "http://127.0.0.1:" + port } ) {
            assertThatThrownBy( () -> connect( "/api/live/Open/Feed", origin, messages, "X-Forwarded-Proto", "https" ) )
                    .as( origin ).isInstanceOf( CompletionException.class ) ;
        }
    }

    // ---------------- SPA files ----------------------------------------------

    @Test
    void pagesAndFilesAreServed() throws Exception {
        for( String path : new String[]{ "/", "/index.html", "/notes/5?x=1" } ) {
            HttpResponse<String> page = get( GUEST, "/apps/demo/main" + path ) ;
            assertThat( page.body() ).isEqualTo( "<p>demo main 1</p>" ) ;
            assertThat( page.headers().firstValue( "Cache-Control" ) ).contains( "no-cache" ) ;
            assertThat( page.headers().firstValue( "Content-Type" ).orElseThrow() ).startsWith( "text/html" ) ;
        }
        HttpResponse<String> hashed = get( GUEST, "/apps/demo/main/app-ABCD1234.js" ) ;
        assertThat( hashed.headers().firstValue( "Cache-Control" ).orElseThrow() ).contains( "max-age=31536000", "immutable" ) ;
        HttpResponse<String> plain = get( GUEST, "/apps/demo/main/plain.js" ) ;
        assertThat( plain.headers().firstValue( "Cache-Control" ) ).contains( "no-cache" ) ;
        assertThat( get( GUEST, "/apps/demo/main/plain.js", "If-None-Match",
                         plain.headers().firstValue( "ETag" ).orElseThrow() ).statusCode() ).isEqualTo( 304 ) ;

        assertThat( get( GUEST, "/apps/demo/main/gone-ABCD1234.js" ).statusCode() ).isEqualTo( 404 ) ;
        assertThat( get( GUEST, "/apps/demo/nothing/" ).statusCode() ).isEqualTo( 404 ) ;
        assertThat( get( GUEST, "/apps/demo" ).statusCode() ).isEqualTo( 404 ) ;
        assertThat( send( GUEST, "POST", "/apps/demo/main/", "" ).statusCode() ).isGreaterThanOrEqualTo( 400 ) ;
        assertThat( location( get( GUEST, "/apps/demo/main?a=b" ) ) ).isEqualTo( "/apps/demo/main/?a=b" ) ;
        assertThat( get( GUEST, "/" ).body() ).isEqualTo( "<p>launchpad</p>" ) ;
        assertThat( get( GUEST, "/some/page" ).body() ).isEqualTo( "<p>launchpad</p>" ) ;
    }

    @Test
    void linksOutOfTheFolderAreNotFollowed() throws Exception {
        Path link = HOME.resolve( "apps/demo/releases/1/ui/main/leak.txt" ) ;
        Files.deleteIfExists( link ) ;
        Files.createSymbolicLink( link, Path.of( "pom.xml" ).toAbsolutePath() ) ;
        assertThat( get( GUEST, "/apps/demo/main/leak.txt" ).statusCode() ).isEqualTo( 404 ) ;
    }

    @Test
    void spasAskForALoginOrRole() throws Exception {
        assertThat( location( get( GUEST, "/apps/demo/inner/a/b?c=d&e=f" ) ) )
                .isEqualTo( "/login?returnTo=%2Fapps%2Fdemo%2Finner%2Fa%2Fb%3Fc%3Dd%26e%3Df" ) ;
        assertThat( get( "user", "/apps/demo/inner/" ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( get( "user", "/apps/demo/admin/" ).statusCode() ).isEqualTo( 403 ) ;
        assertThat( get( "operator", "/apps/demo/admin/" ).statusCode() ).isEqualTo( 200 ) ;
    }

    @Test
    void anotherReleaseGoesLiveWithoutARestart() throws Exception {
        int unused = FakeServers.freePort() ;
        apps.release( "moving", "1", manifest( "moving", unused ) ) ;
        scanner.scan() ;
        String etag = get( GUEST, "/apps/moving/main/" ).headers().firstValue( "ETag" ).orElseThrow() ;
        FakeServers.pause( 5 ) ;
        apps.release( "moving", "2", manifest( "moving", unused ) ) ;
        scanner.scan() ;
        HttpResponse<String> page = get( GUEST, "/apps/moving/main/", "If-None-Match", etag ) ;
        assertThat( page.body() ).isEqualTo( "<p>moving main 2</p>" ) ;
        Files.delete( apps.current( "moving" ) ) ;
        scanner.scan() ;
        assertThat( get( GUEST, "/apps/moving/main/" ).statusCode() ).isEqualTo( 404 ) ;
    }

    // ---------------- The gateway's own API ----------------------------------

    @Test
    void theLaunchpadShowsWhatTheUserMayOpen() throws Exception {
        apps.status( "demo", "tidy", "{\"overall\":\"failed\"}" ) ;
        health.checkAll() ;
        supervisor.refresh() ;
        assertThat( tiles( GUEST ) ).containsExactly( "/apps/dead/main/ DOWN", "/apps/demo/main/ JOB_FAILED",
                                                      "/apps/live/main/ DOWN" ) ;
        assertThat( tiles( "user" ) ).hasSize( 6 ).contains( "/apps/demo/inner/ JOB_FAILED" ) ;
        assertThat( tiles( "operator" ) ).hasSize( 9 ) ;
        apps.status( "demo", "tidy", "{\"overall\":\"ok\"}" ) ;
        assertThat( tiles( GUEST ) ).contains( "/apps/demo/main/ null" ) ;
    }

    @Test
    void theSessionTellsWhoItIs() throws Exception {
        assertThat( json( get( GUEST, "/api/gateway/Session/Me?app=demo" ) ).at( "/data" ).isNull() ).isTrue() ;
        JsonNode me = json( get( "operator", "/api/gateway/Session/Me?app=demo" ) ).at( "/data" ) ;
        assertThat( me.at( "/roles/0" ).asString() ).isEqualTo( "operator" ) ;
        assertThat( json( get( "operator", "/api/gateway/Session/Me?app=gateway" ) )
                .at( "/data/roles/0" ).asString() ).isEqualTo( "admin" ) ;
        assertThat( json( get( "user", "/api/gateway/Session/Me?app=nobody" ) ).at( "/data/roles" ) ).isEmpty() ;
        assertThat( send( "user", "POST", "/api/gateway/Session/Logout", "" )
                .headers().firstValue( "Set-Cookie" ).orElseThrow() ).contains( "Max-Age=0" ) ;
    }

    @ParameterizedTest
    @CsvSource( { "GET, /Job", "GET, /NVPConfig", "PUT, /ClientDataStore/Shared/a/b", "GET, /Anything" } )
    void coresEndpointsAreForAdmins( String method, String path ) throws Exception {
        assertThat( send( GUEST, method, "/api/gateway" + path, "1" ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( send( "user", method, "/api/gateway" + path, "1" ).statusCode() ).isEqualTo( 403 ) ;
        assertThat( send( "operator", method, "/api/gateway" + path, "1" ).statusCode() )
                .isEqualTo( path.equals( "/Anything" ) ? 404 : 200 ) ;
        // Without the prefix there is only the launchpad's page
        assertThat( send( GUEST, method, path, "1" ).body() ).doesNotContain( "\"OK\"" ) ;
    }

    @ParameterizedTest
    @CsvSource( { "/apps/demo/inner/?a=b, /apps/demo/inner/?a=b", "//evil.example, /", "/\\evil.example, /",
                  "http://evil.example, /", "/, /" } )
    void loginReturnsOnlyToThisServer( String returnTo, String expected ) throws Exception {
        String encoded = java.net.URLEncoder.encode( returnTo, java.nio.charset.StandardCharsets.UTF_8 ) ;
        assertThat( location( get( GUEST, "/login?as=user&returnTo=" + encoded ) ) ).isEqualTo( expected ) ;
    }

    // ---------------- Helpers ------------------------------------------------

    private List<String> tiles( String user ) throws Exception {
        JsonNode sections = json( get( user, "/api/gateway/Launchpad" ) ).at( "/data" ) ;
        // Only an admin also gets the gateway's own sections
        assertThat( sections.valueStream().map( s -> s.at( "/section" ).asString() ).toList() )
                .isEqualTo( user.equals( "operator" ) ? List.of( "Aster Platform", "Aster Services", "Tests" ) : List.of( "Tests" ) ) ;
        // These are groups, which have the problem instead of their tiles
        return sections.at( "/" + ( sections.size() - 1 ) + "/entries" ).valueStream()
                .flatMap( e -> e.at( "/tiles" ).valueStream().map( t -> t.at( "/url" ).asString() + " " +
                           ( e.at( "/problem" ).isNull() ? null : e.at( "/problem" ).asString() ) ) )
                .sorted().toList() ;
    }

    private String origin() {
        return "http://127.0.0.1:" + port ;
    }

    private HttpRequest.Builder request( String user, String path, String... headers ) {
        HttpRequest.Builder b = HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + path ) ) ;
        if( user != null ) b.header( "Cookie", "ASTER_SESSION=" + user ).header( "Origin", origin() ) ;
        return headers.length > 0 ? b.headers( headers ) : b ;
    }

    private HttpResponse<String> get( String user, String path, String... headers ) throws Exception {
        return client.send( request( user, path, headers ).build(), BodyHandlers.ofString() ) ;
    }

    private HttpResponse<String> send( String user, String method, String path, String body ) throws Exception {
        return client.send( request( user, path, "Content-Type", "application/json" )
                                    .method( method, BodyPublishers.ofString( body ) ).build(),
                            BodyHandlers.ofString() ) ;
    }

    // The HTTP client would tidy up or refuse some of these paths itself
    private String rawStatus( String path ) throws Exception {
        try( Socket s = new Socket( "127.0.0.1", port ) ) {
            s.getOutputStream().write( ( "GET " + path + " HTTP/1.1\r\nHost: localhost\r\n" +
                    "Cookie: ASTER_SESSION=operator\r\nConnection: close\r\n\r\n" ).getBytes() ) ;
            return new String( s.getInputStream().readNBytes( 12 ) ).substring( 9 ) ;
        }
    }

    private WebSocket connect( String path, String origin, BlockingQueue<String> messages, String... headers ) {
        WebSocket.Builder builder = client.newWebSocketBuilder() ;
        for( int i = 0 ; i < headers.length ; i += 2 ) builder.header( headers[ i ], headers[ i + 1 ] ) ;
        return builder.header( "Origin", origin ).header( "X-Aster-User", "root" )
                .buildAsync( URI.create( "ws://127.0.0.1:" + port + path ), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onText( WebSocket ws, CharSequence data, boolean last ) {
                        messages.add( data.toString() ) ;
                        ws.request( 1 ) ;
                        return null ;
                    }
                } ).join() ;
    }

    private JsonNode json( HttpResponse<String> response ) {
        return mapper.readTree( response.body() ) ;
    }

    private String location( HttpResponse<String> response ) {
        assertThat( response.statusCode() ).isEqualTo( 302 ) ;
        return response.headers().firstValue( "Location" ).orElseThrow() ;
    }
}
