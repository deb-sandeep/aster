package com.sandy.aster.gateway;

import com.sandy.aster.gateway.dao.user.GatewayRole;
import com.sandy.aster.gateway.service.session.LoginThrottle;
import com.sandy.aster.gateway.service.session.SessionService;
import com.sandy.aster.gateway.service.user.UserService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static com.sandy.aster.gateway.TestApps.manifest;
import static org.assertj.core.api.Assertions.assertThat;

/** Real users and sessions, without the development login. */
@ActiveProfiles( "dev" )
@ExtendWith( OutputCaptureExtension.class )
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = { "aster.home=target/aster-home-login", "aster.gateway.dev-login=false",
                                "aster.gateway.password-cost=4" } )
class LoginTest {

    private static final Path HOME = Path.of( "target/aster-home-login" ) ;
    private static final String PASSWORD = "correct horse battery" ;

    private record User( long id, String name, String password, String cookie ) {}

    private static TestDb db ;
    private static HttpServer appServer ;

    @DynamicPropertySource
    static void setUp( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_login_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;

        FileSystemUtils.deleteRecursively( HOME ) ;
        int appPort = FakeServers.freePort() ;
        appServer = FakeServers.http( appPort ) ;
        new TestApps( HOME ).release( "demo", "1", manifest( "demo", appPort ) ) ;
        Path ui = HOME.resolve( "apps/gateway/current/ui" ) ;
        TestApps.write( ui.resolve( "home" ).resolve( "index.html" ), "<p>launchpad</p>" ) ;
        TestApps.write( ui.resolve( "admin" ).resolve( "index.html" ), "<p>admin</p>" ) ;
    }

    @AfterAll
    static void tearDown() throws Exception {
        appServer.stop( 0 ) ;
        db.drop() ;
    }

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;
    @Autowired UserService users ;
    @Autowired SessionService sessions ;
    // Every test comes from the same address, so failures would add up
    @Autowired LoginThrottle throttle ;

    private final HttpClient client = HttpClient.newHttpClient() ;
    private User admin ;

    @BeforeEach
    void anAdmin() throws Exception {
        db.execute( "DELETE FROM app_user" ) ;
        sessions.forgetCached() ;
        throttle.succeeded( "x", "127.0.0.1" ) ;
        String first = users.createOrRestoreAdmin( "boss" ).password() ;
        admin = settled( "boss", first ) ;
    }

    // ---------------- Logging in ---------------------------------------------

    @Test
    void aNewUserHasToChooseAPasswordFirst() throws Exception {
        JsonNode created = json( send( admin.cookie, "POST", "/api/gateway/Admin/User",
                Map.of( "loginName", "asha", "displayName", "Asha", "gatewayRole", "USER" ) ) ).at( "/data" ) ;
        String first = created.at( "/oneTimePassword" ).asString() ;
        assertThat( first ).matches( "([a-z2-9]{4}-){3}[a-z2-9]{4}" ) ;

        assertThat( json( tryLogin( "asha", first ) ).at( "/data/mustChangePassword" ).asBoolean() ).isTrue() ;
        JsonNode adminLogin = json( tryLogin( "boss", PASSWORD ) ).at( "/data" ) ;
        assertThat( adminLogin.at( "/loginName" ).asString() ).isEqualTo( "boss" ) ;
        assertThat( adminLogin.at( "/roles/0" ).asString() ).isEqualTo( "admin" ) ;

        String cookie = login( "asha", first ) ;
        assertThat( me( cookie ).at( "/mustChangePassword" ).asBoolean() ).isTrue() ;
        assertThat( get( cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( get( cookie, "/api/gateway/Account/Session" ).statusCode() ).isEqualTo( 401 ) ;

        assertThat( changePassword( cookie, "wrong", PASSWORD ).statusCode() ).isEqualTo( 400 ) ;
        assertThat( changePassword( cookie, first, "too short" ).statusCode() ).isEqualTo( 400 ) ;
        assertThat( changePassword( cookie, first, "x".repeat( 73 ) ).statusCode() ).isEqualTo( 400 ) ;
        assertThat( changePassword( cookie, first, first ).statusCode() ).isEqualTo( 400 ) ;
        assertThat( changePassword( cookie, first, PASSWORD ).statusCode() ).isEqualTo( 200 ) ;

        assertThat( me( cookie ).at( "/mustChangePassword" ).asBoolean() ).isFalse() ;
        assertThat( get( cookie, "/api/demo/Login/x" ).body() )
                .contains( "x-aster-user=asha\n", "x-aster-user-id=" + created.at( "/id" ).asLong() + "\n" ) ;
        assertThat( tryLogin( "asha", first ).statusCode() ).isEqualTo( 401 ) ;
    }

    @Test
    void failuresLookTheSame() throws Exception {
        User asha = user( "asha" ) ;
        send( admin.cookie, "PUT", "/api/gateway/Admin/User/" + asha.id,
              Map.of( "displayName", "A", "gatewayRole", "USER", "enabled", false ) ) ;
        for( String[] attempt : new String[][]{ { "boss", "wrong" }, { "nobody", PASSWORD }, { "asha", PASSWORD } } ) {
            HttpResponse<String> r = tryLogin( attempt[ 0 ], attempt[ 1 ] ) ;
            assertThat( r.statusCode() ).isEqualTo( 401 ) ;
            assertThat( json( r ).at( "/executionResult/message" ).asString() ).isEqualTo( "Wrong login name or password" ) ;
            assertThat( r.headers().firstValue( "Set-Cookie" ) ).isEmpty() ;
        }
    }

    @Test
    void guessingIsSlowedDownEvenAllAtOnce() throws Exception {
        List<CompletableFuture<HttpResponse<String>>> all = new ArrayList<>() ;
        for( int i = 0; i < 20; i++ ) {
            all.add( client.sendAsync( request( null, "/api/gateway/Session/Login" )
                    .POST( body( Map.of( "loginName", "boss", "password", "guess" + i ) ) ).build(),
                    BodyHandlers.ofString() ) ) ;
        }
        List<Integer> codes = all.stream().map( f -> f.join().statusCode() ).toList() ;
        assertThat( codes.stream().filter( c -> c == 401 ) ).hasSize( 5 ) ;
        assertThat( codes.stream().filter( c -> c == 429 ) ).hasSize( 15 ) ;

        // The right password has to wait too
        HttpResponse<String> r = tryLogin( "boss", PASSWORD ) ;
        assertThat( r.statusCode() ).isEqualTo( 429 ) ;
        assertThat( r.headers().firstValueAsLong( "Retry-After" ).orElseThrow() ).isBetween( 1L, 6L ) ;
        throttle.succeeded( "boss", "127.0.0.1" ) ;
        assertThat( tryLogin( "boss", PASSWORD ).statusCode() ).isEqualTo( 200 ) ;
    }

    @Test
    void theCookieIsProtectedAndNotPassedOn() throws Exception {
        String header = tryLogin( "boss", PASSWORD ).headers().firstValue( "Set-Cookie" ).orElseThrow() ;
        assertThat( header ).contains( "HttpOnly", "SameSite=Lax", "Path=/" ) ;
        assertThat( get( admin.cookie, "/api/demo/Open/x" ).body() ).doesNotContain( "ASTER_SESSION" )
                                                                    .contains( "x-aster-user=boss" ) ;
        assertThat( get( null, "/api/demo/Open/x", "Cookie", "a=b; __Host-ASTER_SESSION=t" ).body() )
                .contains( "cookie=a=b\n" ) ;
    }

    // ---------------- What changes at once -----------------------------------

    @Test
    void rolesApplyToTheNextRequest() throws Exception {
        User asha = user( "asha" ) ;
        assertThat( get( asha.cookie, "/api/demo/Other" ).statusCode() ).isEqualTo( 403 ) ;
        String role = "/api/gateway/Admin/User/" + asha.id + "/Role" ;
        JsonNode granted = json( send( admin.cookie, "PUT", role,
                                       Map.of( "appId", "demo", "roles", List.of( "operator" ) ) ) ) ;
        assertThat( granted.at( "/data/roles/demo/0" ).asString() ).isEqualTo( "operator" ) ;
        assertThat( get( asha.cookie, "/api/demo/Other" ).body() ).contains( "x-aster-roles=operator\n" ) ;
        assertThat( get( asha.cookie, "/apps/demo/admin/" ).statusCode() ).isEqualTo( 200 ) ;

        send( admin.cookie, "PUT", role, Map.of( "appId", "demo", "roles", List.of() ) ) ;
        assertThat( get( asha.cookie, "/api/demo/Other" ).statusCode() ).isEqualTo( 403 ) ;

        assertThat( send( admin.cookie, "PUT", role, Map.of( "appId", "demo", "roles", List.of( "king" ) ) )
                .statusCode() ).isEqualTo( 400 ) ;
        assertThat( send( admin.cookie, "PUT", role, Map.of( "appId", "none", "roles", List.of( "operator" ) ) )
                .statusCode() ).isEqualTo( 400 ) ;
    }

    @Test
    void disablingEndsEverythingAtOnce() throws Exception {
        User asha = user( "asha" ) ;
        String second = login( "asha", PASSWORD ) ;
        assertThat( get( second, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 200 ) ;
        String path = "/api/gateway/Admin/User/" + asha.id ;
        send( admin.cookie, "PUT", path, Map.of( "displayName", "A", "gatewayRole", "USER", "enabled", false ) ) ;
        assertThat( get( asha.cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( get( second, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( tryLogin( "asha", PASSWORD ).statusCode() ).isEqualTo( 401 ) ;
        // Old sessions don't come back with the user
        send( admin.cookie, "PUT", path, Map.of( "displayName", "A", "gatewayRole", "USER", "enabled", true ) ) ;
        assertThat( get( asha.cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( tryLogin( "asha", PASSWORD ).statusCode() ).isEqualTo( 200 ) ;
    }

    @Test
    void usersManageTheirOwnSessionsOnly() throws Exception {
        User asha = user( "asha" ) ;
        String phone = login( "asha", PASSWORD ) ;
        JsonNode list = json( get( asha.cookie, "/api/gateway/Account/Session" ) ).at( "/data" ) ;
        assertThat( list.size() ).isEqualTo( 2 ) ;
        long other = list.valueStream().filter( s -> !s.at( "/isCurrent" ).asBoolean() )
                         .findFirst().orElseThrow().at( "/id" ).asLong() ;
        assertThat( send( admin.cookie, "DELETE", "/api/gateway/Account/Session/" + other, null ).statusCode() ).isEqualTo( 404 ) ;
        assertThat( get( phone, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( send( asha.cookie, "DELETE", "/api/gateway/Account/Session/" + other, null ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( get( phone, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;

        // Changing the password keeps this session and ends the others
        String third = login( "asha", PASSWORD ) ;
        assertThat( changePassword( asha.cookie, PASSWORD, "another good one" ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( get( asha.cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( get( third, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;

        assertThat( send( asha.cookie, "POST", "/api/gateway/Session/Logout", null ).headers()
                .firstValue( "Set-Cookie" ).orElseThrow() ).contains( "Max-Age=0" ) ;
        assertThat( get( asha.cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;
    }

    @Test
    void sessionsEndAfterAWhile() throws Exception {
        assertThat( get( admin.cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 200 ) ;
        db.execute( "UPDATE app_session SET last_used_at = UTC_TIMESTAMP() - INTERVAL 31 DAY" ) ;
        sessions.forgetCached() ;
        assertThat( get( admin.cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;
        db.execute( "UPDATE app_session SET last_used_at = UTC_TIMESTAMP(), created_at = UTC_TIMESTAMP() - INTERVAL 181 DAY" ) ;
        sessions.forgetCached() ;
        assertThat( get( admin.cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;
        sessions.cleanUp() ;
        assertThat( db.value( "SELECT COUNT(*) FROM app_session" ) ).isEqualTo( "0" ) ;
    }

    @Test
    void usingASessionKeepsItAlive() throws Exception {
        db.execute( "UPDATE app_session SET last_used_at = UTC_TIMESTAMP() - INTERVAL 29 DAY" ) ;
        sessions.forgetCached() ;
        assertThat( get( admin.cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( db.value( "SELECT COUNT(*) FROM app_session WHERE last_used_at > UTC_TIMESTAMP() - INTERVAL 1 DAY" ) )
                .isEqualTo( "1" ) ;
    }

    // ---------------- Admins -------------------------------------------------

    @ParameterizedTest
    @CsvSource( { "GET, /Admin/User", "POST, /Admin/User", "GET, /Admin/User/1", "PUT, /Admin/User/1", "DELETE, /Admin/User/1",
                  "POST, /Admin/User/1/ResetPassword", "PUT, /Admin/User/1/Role", "GET, /Admin/User/1/Session",
                  "DELETE, /Admin/User/1/Session", "GET, /Admin/Role", "GET, /Admin/Later" } )
    void adminApisAreForAdmins( String method, String path ) throws Exception {
        assertThat( send( null, method, "/api/gateway" + path, Map.of() ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( send( user( "asha" ).cookie, method, "/api/gateway" + path, Map.of() ).statusCode() ).isEqualTo( 403 ) ;
    }

    @Test
    void theAdminPagesAreForAdmins() throws Exception {
        assertThat( get( null, "/admin/users" ).headers().firstValue( "Location" ) ).contains( "/login?returnTo=%2Fadmin%2Fusers" ) ;
        assertThat( get( user( "asha" ).cookie, "/admin/" ).statusCode() ).isEqualTo( 403 ) ;
        assertThat( get( admin.cookie, "/admin/users" ).body() ).isEqualTo( "<p>admin</p>" ) ;
        assertThat( get( admin.cookie, "/admin" ).headers().firstValue( "Location" ) ).contains( "/admin/" ) ;
    }

    @Test
    void theLastAdminStays() throws Exception {
        String path = "/api/gateway/Admin/User/" + admin.id ;
        assertThat( send( admin.cookie, "DELETE", path, null ).statusCode() ).isEqualTo( 409 ) ;
        assertThat( send( admin.cookie, "PUT", path, Map.of( "displayName", "B", "gatewayRole", "USER", "enabled", true ) )
                .statusCode() ).isEqualTo( 409 ) ;
        assertThat( send( admin.cookie, "PUT", path, Map.of( "displayName", "B", "gatewayRole", "ADMIN", "enabled", false ) )
                .statusCode() ).isEqualTo( 409 ) ;

        // Two admins who remove each other at the same moment
        long second = users.createOrRestoreAdmin( "boss2" ).userId() ;
        List<CompletableFuture<HttpResponse<String>>> both = new ArrayList<>() ;
        for( long id : new long[]{ admin.id, second } ) {
            both.add( client.sendAsync( request( admin.cookie, "/api/gateway/Admin/User/" + id ).DELETE().build(),
                                        BodyHandlers.ofString() ) ) ;
        }
        both.forEach( CompletableFuture::join ) ;
        assertThat( db.value( "SELECT COUNT(*) FROM app_user WHERE gateway_role = 'ADMIN' AND enabled" ) ).isEqualTo( "1" ) ;
    }

    @Test
    void anAdminCanBeRestoredFromTheServer() throws Exception {
        User asha = user( "asha" ) ;
        send( admin.cookie, "PUT", "/api/gateway/Admin/User/" + asha.id,
              Map.of( "displayName", "A", "gatewayRole", "USER", "enabled", false ) ) ;
        String cookie = settled( "asha", users.createOrRestoreAdmin( "asha" ).password() ).cookie ;
        assertThat( get( cookie, "/api/gateway/Admin/User" ).statusCode() ).isEqualTo( 200 ) ;
    }

    @Test
    void loginNamesAreUniqueAndIdsAreNotReused() throws Exception {
        User asha = user( "asha" ) ;
        Map<String, String> again = Map.of( "loginName", "asha", "displayName", "B", "gatewayRole", "USER" ) ;
        assertThat( send( admin.cookie, "POST", "/api/gateway/Admin/User", again ).statusCode() ).isEqualTo( 409 ) ;
        for( String name : List.of( "Asha", "a", "a b", "-ab", "x".repeat( 65 ) ) ) {
            assertThat( send( admin.cookie, "POST", "/api/gateway/Admin/User",
                    Map.of( "loginName", name, "displayName", "B", "gatewayRole", "USER" ) ).statusCode() ).isEqualTo( 400 ) ;
        }
        assertThat( send( admin.cookie, "DELETE", "/api/gateway/Admin/User/" + asha.id, null ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( get( asha.cookie, "/api/demo/Login/x" ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( user( "asha" ).id ).isGreaterThan( asha.id ) ;
    }

    // ---------------- Other web sites ----------------------------------------

    @Test
    void otherSitesCanNotActForAUser() throws Exception {
        String own = "http://127.0.0.1:" + port ;
        for( String origin : new String[]{ "http://evil.example", "https://127.0.0.1:" + port, "http://127.0.0.1", "null", null } ) {
            assertThat( post( admin.cookie, "/api/demo/Open/x", origin ) ).as( origin ).isEqualTo( 403 ) ;
            assertThat( post( null, "/api/gateway/Session/Login", origin ) ).isEqualTo( 403 ) ;
            assertThat( upgrade( origin ) ).isEqualTo( "403" ) ;
        }
        assertThat( post( admin.cookie, "/api/demo/Open/x", own ) ).isEqualTo( 200 ) ;
        // Nothing to misuse without a session
        assertThat( post( null, "/api/demo/Open/x", null ) ).isEqualTo( 200 ) ;
        assertThat( get( admin.cookie, "/" ).headers().firstValue( "Content-Security-Policy" ) ).contains( "frame-ancestors 'self'" ) ;
    }

    private int post( String cookie, String path, String origin ) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + path ) )
                .header( "Content-Type", "application/json" ).POST( BodyPublishers.ofString( "{}" ) ) ;
        if( cookie != null ) b.header( "Cookie", cookie ) ;
        if( origin != null ) b.header( "Origin", origin ) ;
        return client.send( b.build(), BodyHandlers.discarding() ).statusCode() ;
    }

    private String upgrade( String origin ) throws Exception {
        try( Socket s = new Socket( "127.0.0.1", port ) ) {
            s.getOutputStream().write( ( "GET /api/demo/Open/Feed HTTP/1.1\r\nHost: 127.0.0.1:" + port +
                    "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\n" +
                    "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nCookie: " + admin.cookie + "\r\n" +
                    ( origin == null ? "" : "Origin: " + origin + "\r\n" ) + "\r\n" ).getBytes() ) ;
            return new String( s.getInputStream().readNBytes( 12 ) ).substring( 9 ) ;
        }
    }

    // ---------------- Secrets and history ------------------------------------

    @Test
    void secretsAreWrittenNowhere( CapturedOutput output ) throws Exception {
        User asha = user( "asha" ) ;
        tryLogin( "asha", "a wrong password" ) ;
        tryLogin( "typed-the-password-here", "x" ) ;
        String token = asha.cookie.substring( asha.cookie.indexOf( '=' ) + 1 ) ;

        String everything = output.getAll() ;
        assertThat( everything ).contains( "LOGIN null by asha: REFUSED" ) ;
        for( String table : List.of( "app_user", "app_session", "audit_log" ) ) {
            everything += db.dump( table ) ;
        }
        assertThat( everything ).doesNotContain( PASSWORD, asha.password, "a wrong password", "typed-the-password-here", token ) ;

        String history = db.dump( "audit_log" ) ;
        assertThat( history ).contains( "USER_CREATED", "PASSWORD_CHANGED", "LOGIN", "REFUSED", "asha", "boss" ) ;
        send( admin.cookie, "DELETE", "/api/gateway/Admin/User/" + asha.id, null ) ;
        assertThat( db.dump( "audit_log" ) ).startsWith( history ).contains( "USER_DELETED" ) ;
    }

    // ---------------- Helpers ------------------------------------------------

    private User user( String name ) throws Exception {
        return settled( name, users.create( name, name, GatewayRole.USER ).password() ) ;
    }

    /** Logs in with a one-time password and changes it. */
    private User settled( String name, String first ) throws Exception {
        String cookie = login( name, first ) ;
        assertThat( changePassword( cookie, first, PASSWORD ).statusCode() ).isEqualTo( 200 ) ;
        return new User( me( cookie ).at( "/id" ).asLong(), name, first, cookie ) ;
    }

    private String login( String name, String password ) throws Exception {
        HttpResponse<String> r = tryLogin( name, password ) ;
        assertThat( r.statusCode() ).as( r.body() ).isEqualTo( 200 ) ;
        return r.headers().allValues( "Set-Cookie" ).getLast().split( ";" )[ 0 ] ;
    }

    private HttpResponse<String> tryLogin( String name, String password ) throws Exception {
        return send( null, "POST", "/api/gateway/Session/Login", Map.of( "loginName", name, "password", password ) ) ;
    }

    private HttpResponse<String> changePassword( String cookie, String current, String next ) throws Exception {
        return send( cookie, "PUT", "/api/gateway/Account/Password",
                     Map.of( "currentPassword", current, "newPassword", next ) ) ;
    }

    private JsonNode me( String cookie ) throws Exception {
        return json( get( cookie, "/api/gateway/Session/Me?app=demo" ) ).at( "/data" ) ;
    }

    private HttpRequest.Builder request( String cookie, String path, String... headers ) {
        HttpRequest.Builder b = HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + path ) )
                .header( "Origin", "http://127.0.0.1:" + port ).header( "Content-Type", "application/json" ) ;
        if( cookie != null ) b.header( "Cookie", cookie ) ;
        return headers.length > 0 ? b.headers( headers ) : b ;
    }

    private HttpRequest.BodyPublisher body( Object data ) {
        return data == null ? BodyPublishers.noBody() : BodyPublishers.ofString( mapper.writeValueAsString( data ) ) ;
    }

    private HttpResponse<String> get( String cookie, String path, String... headers ) throws Exception {
        return client.send( request( cookie, path, headers ).build(), BodyHandlers.ofString() ) ;
    }

    private HttpResponse<String> send( String cookie, String method, String path, Object data ) throws Exception {
        return client.send( request( cookie, path ).method( method, body( data ) ).build(), BodyHandlers.ofString() ) ;
    }

    private JsonNode json( HttpResponse<String> response ) {
        return mapper.readTree( response.body() ) ;
    }
}
