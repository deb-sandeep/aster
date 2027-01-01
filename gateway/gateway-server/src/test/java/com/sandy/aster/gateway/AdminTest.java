package com.sandy.aster.gateway;

import com.sandy.aster.gateway.dao.launchpad.LaunchpadSetting;
import com.sandy.aster.gateway.dao.launchpad.repo.LaunchpadSettingRepo;
import com.sandy.aster.gateway.service.control.AppSupervisor;
import com.sandy.aster.gateway.service.launchpad.LaunchpadService;
import com.sandy.aster.gateway.service.launchpad.LinkService;
import com.sandy.aster.gateway.service.registry.AppScanner;
import com.sandy.aster.gateway.service.status.HealthChecker;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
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

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The admin pages' APIs, and what they change on the launchpad. */
@ActiveProfiles( "dev" )
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = "aster.home=target/aster-home-admin" )
class AdminTest {

    private static final Path HOME = Path.of( "target/aster-home-admin" ) ;
    private static final String GUEST = "guest" ;
    private static final String USER = "user" ;
    // Has the gateway's admin role
    private static final String ADMIN = "operator" ;

    private static TestDb db ;
    private static TestApps apps ;
    private static HttpServer appServer ;
    private static int appPort ;

    @DynamicPropertySource
    static void setUp( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_admin_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
        FileSystemUtils.deleteRecursively( HOME ) ;
        apps = new TestApps( HOME ) ;
        appPort = FakeServers.freePort() ;
        appServer = FakeServers.http( appPort ) ;
        apps.release( "demo", "1", grouped( "1.0.0" ) ) ;
        apps.release( "single", "1", """
                { "contract": 1, "id": "single", "name": "Single", "version": "1.0.0", "section": "Tests",
                  "spas": [ { "id": "main", "name": "Alone", "icon": "x", "color": "#ffffff", "access": "open" } ] }
                """ ) ;
        TestApps.write( HOME.resolve( "logs/demo/app.log" ), "2026-12-25 10:00:00.000 INFO  [r1] Thing - <b>Hello</b>\n" ) ;
        TestApps.write( HOME.resolve( "secret" ), "secret" ) ;
    }

    /** An open SPA with a tile for operators, and an SPA without a tile of its own. */
    private static String grouped( String version ) {
        return """
               { "contract": 1, "id": "demo", "name": "Demo", "version": "%s", "section": "Tests",
                 "server": { "port": %d },
                 "spas": [ { "id": "main", "name": "Main", "icon": "x", "color": "#ffffff", "access": "open" },
                           { "id": "inner", "name": "Inner", "icon": "x", "color": "#ffffff", "access": "login", "tile": false } ],
                 "tiles": [ { "spa": "main", "path": "/jobs", "name": "Jobs", "icon": "x", "color": "#ffffff", "access": "role:operator" },
                            { "spa": "inner", "path": "/a", "name": "A page", "icon": "x", "color": "#ffffff", "access": "open" } ],
                 "roles": [ "operator" ], "api": { "access": "login" } }
               """.formatted( version, appPort ) ;
    }

    @AfterAll
    static void tearDown() throws Exception {
        appServer.stop( 0 ) ;
        db.drop() ;
    }

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;
    @Autowired AppScanner scanner ;
    @Autowired AppSupervisor supervisor ;
    @Autowired HealthChecker health ;
    @Autowired LinkService links ;
    @Autowired LaunchpadService launchpad ;
    @Autowired LaunchpadSettingRepo settingRepo ;

    private final HttpClient client = HttpClient.newHttpClient() ;

    @BeforeEach
    void nothingArranged() throws Exception {
        db.execute( "DELETE FROM launchpad_setting" ) ;
        db.execute( "DELETE FROM external_link" ) ;
        health.checkAll() ;
        supervisor.refresh() ;
    }

    // ---------------- Access -------------------------------------------------

    @ParameterizedTest
    @CsvSource( { "GET, App", "GET, App/demo", "POST, App/demo/Start", "POST, App/demo/Stop", "POST, App/demo/Restart",
                  "GET, App/demo/Log", "GET, App/demo/Log/app.log", "GET, App/demo/Log/Search?text=x",
                  "GET, App/demo/Log/app.log/Download", "DELETE, App/demo/Log", "GET, Launchpad", "PUT, Launchpad",
                  "GET, Link", "POST, Link", "PUT, Link/1", "DELETE, Link/1", "GET, Audit", "GET, Audit/Action" } )
    void onlyAdminsMayUseThem( String method, String path ) throws Exception {
        assertThat( send( GUEST, method, "/Admin/" + path, null ).statusCode() ).isEqualTo( 401 ) ;
        assertThat( send( USER, method, "/Admin/" + path, null ).statusCode() ).isEqualTo( 403 ) ;
    }

    // ---------------- Applications and logs ----------------------------------

    @Test
    void listsApplications() throws Exception {
        apps.status( "demo", "tidy", "{\"overall\":\"failed\",\"headline\":\"Oh\",\"last_run\":{\"start\":\"2026-12-25T01:00:00Z\"}}" ) ;
        JsonNode all = data( ADMIN, "/Admin/App" ) ;
        assertThat( all.valueStream().map( a -> a.at( "/id" ).asString() + " " + a.at( "/state" ).asString( "" ) ) )
                .containsExactly( "gateway RUNNING", "demo RUNNING", "single " ) ;
        assertThat( all.at( "/1/jobs/0/headline" ).asString() ).isEqualTo( "Oh" ) ;
        assertThat( all.at( "/1/jobs/0/problem" ).asString() ).isEqualTo( "JOB_FAILED" ) ;
        Files.delete( HOME.resolve( "status/demo/tidy.json" ) ) ;

        // Nothing is controlled in development
        assertThat( all.at( "/1/canControl" ).asBoolean() ).isFalse() ;
        assertThat( send( ADMIN, "POST", "/Admin/App/demo/Stop", null ).statusCode() ).isEqualTo( 409 ) ;
        assertThat( send( ADMIN, "POST", "/Admin/App/nothing/Stop", null ).statusCode() ).isEqualTo( 404 ) ;
    }

    @Test
    void servesLogs() throws Exception {
        assertThat( data( ADMIN, "/Admin/App/demo/Log" ).at( "/0/name" ).asString() ).isEqualTo( "app.log" ) ;
        JsonNode part = data( ADMIN, "/Admin/App/demo/Log/app.log" ) ;
        assertThat( part.at( "/entries/0/text" ).asString() ).endsWith( "<b>Hello</b>" ) ;
        assertThat( data( ADMIN, "/Admin/App/demo/Log/app.log?after=" + part.at( "/end" ).asLong() + "&key=" +
                                 part.at( "/key" ).asString() ).at( "/restarted" ).asBoolean() ).isFalse() ;
        assertThat( data( ADMIN, "/Admin/App/demo/Log/Search?text=hello" ).at( "/found" ).size() ).isEqualTo( 1 ) ;

        HttpResponse<String> file = send( ADMIN, "GET", "/Admin/App/demo/Log/app.log/Download", null ) ;
        assertThat( file.body() ).endsWith( "<b>Hello</b>\n" ) ;
        assertThat( file.headers().firstValue( "Content-Disposition" ).orElseThrow() ).contains( "attachment", "demo-app.log" ) ;
        assertThat( file.headers().firstValue( "Content-Type" ).orElseThrow() ).startsWith( "text/plain" ) ;
        assertThat( file.headers().firstValue( "X-Content-Type-Options" ).orElseThrow() ).isEqualTo( "nosniff" ) ;
    }

    @ParameterizedTest
    @ValueSource( strings = { "demo/Log/..%2f..%2f..%2fsecret", "demo/Log/%2e%2e%2f%2e%2e%2fsecret", "..%2f/Log/secret",
                              "../Log/secret", "demo/Log/secret", "demo/Log/..%2f..%2f..%2fsecret/Download", "%2e%2e/Log",
                              "..;/Log", "nothing/Log" } )
    void namesNeverLeaveTheFolder( String path ) throws Exception {
        HttpResponse<String> r = send( ADMIN, "GET", "/Admin/App/" + path, null ) ;
        assertThat( r.statusCode() ).isIn( 400, 404 ) ;
        assertThat( r.body() ).doesNotContain( "secret\"" ) ;
    }

    // ---------------- Launchpad ----------------------------------------------

    @Test
    void groupsTheTilesOfAnApplication() throws Exception {
        assertThat( shown( ADMIN ) ).containsExactly( "Aster Platform: Applications", "Aster Platform: Docs",
                                                      "Aster Platform: History", "Aster Platform: Launchpad",
                                                      "Aster Platform: Users", "Aster Services: Mail", "Tests: Alone",
                                                      "Tests: Demo[A page, Jobs, Main]" ) ;
        assertThat( shown( USER ) ).containsExactly( "Tests: Alone", "Tests: Demo[A page, Main]" ) ;
        // 'A page' says open, but its SPA needs a login
        assertThat( shown( GUEST ) ).containsExactly( "Tests: Alone", "Tests: Demo[Main]" ) ;
    }

    @Test
    void keepsTheOrderThatWasChosen() throws Exception {
        List<Map<String, Object>> items = items() ;
        Collections.reverse( items ) ;
        items.stream().filter( i -> Set.of( "tile:demo/main/jobs", "tile:gateway/admin/docs" ).contains( i.get( "key" ) ) )
             .forEach( i -> i.put( "hidden", true ) ) ;
        assertThat( send( ADMIN, "PUT", "/Admin/Launchpad", items ).statusCode() ).isEqualTo( 200 ) ;
        List<String> expected = List.of( "Tests: Demo[Main, A page]", "Tests: Alone", "Aster Services: Mail",
                                         "Aster Platform: Users", "Aster Platform: Launchpad",
                                         "Aster Platform: History", "Aster Platform: Applications" ) ;
        assertThat( shown( ADMIN ) ).isEqualTo( expected ) ;

        apps.release( "demo", "2", grouped( "1.1.0" ) ) ;
        scanner.scan() ;
        assertThat( shown( ADMIN ) ).isEqualTo( expected ) ;
        assertThat( db.value( "SELECT CONCAT( target, ' ', detail ) FROM audit_log WHERE action = 'NEW_VERSION' ORDER BY id DESC" ) )
                .isEqualTo( "demo 1.0.0 to 1.1.0" ) ;

        items.stream().filter( i -> i.get( "key" ).equals( "section:Tests" ) ).forEach( i -> i.put( "hidden", true ) ) ;
        send( ADMIN, "PUT", "/Admin/Launchpad", items ) ;
        assertThat( shown( ADMIN ) ).isEqualTo( expected.subList( 2, 7 ) ) ;
        assertThat( items() ).hasSameSizeAs( items ) ;
    }

    @Test
    void sectionsStayInTheirColumn() throws Exception {
        assertThat( columns() ).containsExactly( "Aster Platform 1", "Aster Services 1", "Tests 1" ) ;
        List<Map<String, Object>> items = items() ;
        items.stream().filter( i -> i.get( "key" ).equals( "section:Aster Platform" ) ).forEach( i -> i.put( "column", 2 ) ) ;
        assertThat( send( ADMIN, "PUT", "/Admin/Launchpad", items ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( columns() ).containsExactly( "Aster Services 1", "Tests 1", "Aster Platform 2" ) ;

        // Without a column, it stays where it is
        assertThat( send( ADMIN, "PUT", "/Admin/Launchpad", items() ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( columns() ).containsExactly( "Aster Services 1", "Tests 1", "Aster Platform 2" ) ;

        items.getFirst().put( "column", 3 ) ;
        assertThat( send( ADMIN, "PUT", "/Admin/Launchpad", items ).statusCode() ).isEqualTo( 400 ) ;
    }

    @Test
    void refusesAnImpossibleOrder() throws Exception {
        for( String key : new String[]{ "tile:other/x/", "", "section:x" } ) {
            assertThat( send( ADMIN, "PUT", "/Admin/Launchpad", List.of( Map.of( "key", key, "hidden", false ) ) ).statusCode() )
                    .isEqualTo( 400 ) ;
        }
        assertThat( send( ADMIN, "PUT", "/Admin/Launchpad", List.of( Map.of( "key", "tile:gateway/admin/launchpad", "hidden", true ) ) )
                            .statusCode() ).isEqualTo( 400 ) ;
        assertThat( db.value( "SELECT COUNT(*) FROM launchpad_setting" ) ).isEqualTo( "0" ) ;
    }

    @Test
    void forgetsWhatIsLongGone() throws Exception {
        for( String[] s : new String[][]{ { "tile:old/x/", "91" }, { "tile:recent/x/", "89" }, { "tile:single/main/", "91" } } ) {
            LaunchpadSetting setting = new LaunchpadSetting() ;
            setting.setItemKey( s[ 0 ] ) ;
            setting.setLastSeenAt( Instant.now().minusSeconds( Long.parseLong( s[ 1 ] ) * 86400 ) ) ;
            settingRepo.save( setting ) ;
        }
        launchpad.forgetUnseen() ;
        assertThat( settingRepo.findAll() ).extracting( LaunchpadSetting::getItemKey )
                                           .containsExactlyInAnyOrder( "tile:recent/x/", "tile:single/main/" ) ;
    }

    // ---------------- Links --------------------------------------------------

    @Test
    void linksAreTilesToo() throws Exception {
        String up = "http://127.0.0.1:" + appPort + "/" ;
        long id = json( send( ADMIN, "POST", "/Admin/Link", link( "Chat", "vnc://server", "open", up ) ) ).at( "/data/id" ).asLong() ;
        send( ADMIN, "POST", "/Admin/Link", link( "Secret", "https://x/", "role:admin", null ) ) ;
        assertThat( shown( GUEST ) ).contains( "Tests: Chat" ).doesNotContain( "Tests: Secret" ) ;
        assertThat( shown( ADMIN ) ).contains( "Tests: Secret" ) ;

        links.checkAll() ;
        assertThat( problemOf( "Chat" ) ).isNull() ;
        String down = "http://127.0.0.1:" + FakeServers.freePort() + "/" ;
        send( ADMIN, "PUT", "/Admin/Link/" + id, link( "Talk", "http://x/", "open", down ) ) ;
        assertThat( problemOf( "Talk" ) ).isNull() ;
        links.checkAll() ;
        assertThat( problemOf( "Talk" ) ).isEqualTo( "DOWN" ) ;

        assertThat( send( ADMIN, "DELETE", "/Admin/Link/" + id, null ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( shown( GUEST ) ).doesNotContain( "Tests: Talk" ) ;
        assertThat( send( ADMIN, "DELETE", "/Admin/Link/" + id, null ).statusCode() ).isEqualTo( 404 ) ;
        assertThat( send( ADMIN, "PUT", "/Admin/Link/" + id, link( "x", "http://x/", "open", null ) ).statusCode() ).isEqualTo( 404 ) ;
    }

    @Test
    void groupsLinks() throws Exception {
        String up = "http://127.0.0.1:" + appPort + "/" ;
        String down = "http://127.0.0.1:" + FakeServers.freePort() + "/" ;
        addGrouped( "Books", "Tools", "open", down ) ;
        long id = addGrouped( "Accounts", "tools", "open", up ) ;
        addGrouped( "Secret", " Tools ", "role:admin", up ) ;
        addGrouped( "Plain", " ", "open", null ) ;
        assertThat( shown( GUEST ) ).contains( "Tests: Plain", "Tests: tools[Accounts, Books]" ) ;
        assertThat( shown( ADMIN ) ).contains( "Tests: tools[Accounts, Books, Secret]" ) ;

        // Only one is down, so the tile says so and not the group
        links.checkAll() ;
        JsonNode group = groupOfLinks() ;
        assertThat( group.at( "/problem" ).isNull() ).isTrue() ;
        assertThat( group.at( "/tiles/0/problem" ).isNull() ).isTrue() ;
        assertThat( group.at( "/tiles/1/problem" ).asString() ).isEqualTo( "DOWN" ) ;

        List<Map<String, Object>> items = items() ;
        Collections.reverse( items ) ;
        assertThat( send( ADMIN, "PUT", "/Admin/Launchpad", items ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( shown( ADMIN ) ).contains( "Tests: tools[Secret, Books, Accounts]" ) ;
        items.stream().filter( i -> i.get( "key" ).equals( "group:Tests/tools" ) ).forEach( i -> i.put( "hidden", true ) ) ;
        send( ADMIN, "PUT", "/Admin/Launchpad", items ) ;
        assertThat( shown( ADMIN ) ).noneMatch( s -> s.contains( "tools" ) ) ;

        // Out of the group again
        send( ADMIN, "PUT", "/Admin/Link/" + id, link( "Accounts", "http://x/", "open", null ) ) ;
        assertThat( shown( GUEST ) ).contains( "Tests: Accounts" ) ;

        Map<String, Object> tooLong = link( "x", "http://x/", "open", null ) ;
        tooLong.put( "group", "x".repeat( 41 ) ) ;
        assertThat( send( ADMIN, "POST", "/Admin/Link", tooLong ).statusCode() ).isEqualTo( 400 ) ;
    }

    @Test
    void aGroupSaysWhatAllItsLinksHave() throws Exception {
        String down = "http://127.0.0.1:" + FakeServers.freePort() + "/" ;
        addGrouped( "One", "tools", "open", down ) ;
        addGrouped( "Two", "tools", "open", down ) ;
        links.checkAll() ;
        JsonNode group = groupOfLinks() ;
        assertThat( group.at( "/problem" ).asString() ).isEqualTo( "DOWN" ) ;
        assertThat( group.at( "/tiles/0/problem" ).isNull() ).isTrue() ;
    }

    @ParameterizedTest
    @ValueSource( strings = { "javascript:alert(1)", "JavaScript://x/%0aalert(1)", "data:text/html,x", "file:///etc/passwd", "//x/", "/x",
                              "http:///x", "http://user:pw@x/", "x", "", " javascript:alert(1)" } )
    void refusesDangerousLinks( String url ) throws Exception {
        assertThat( send( ADMIN, "POST", "/Admin/Link", link( "x", url, "open", null ) ).statusCode() ).isEqualTo( 400 ) ;
        if( !url.isEmpty() ) {
            assertThat( send( ADMIN, "POST", "/Admin/Link", link( "x", "http://x/", "open", url ) ).statusCode() ).isEqualTo( 400 ) ;
        }
        assertThat( db.value( "SELECT COUNT(*) FROM external_link" ) ).isEqualTo( "0" ) ;
    }

    // ---------------- History ------------------------------------------------

    @Test
    void searchesTheHistory() throws Exception {
        db.execute( "DELETE FROM audit_log" ) ;
        for( int i = 1; i <= 3; i++ ) send( ADMIN, "POST", "/Admin/Link", link( "Link_" + i, "http://x/", "open", null ) ) ;
        assertThat( targets( "" ) ).containsExactly( "Link_3", "Link_2", "Link_1" ) ;
        assertThat( targets( "?size=2&page=1" ) ).containsExactly( "Link_1" ) ;
        assertThat( targets( "?target=k_2" ) ).containsExactly( "Link_2" ) ;
        assertThat( targets( "?target=%25" ) ).isEmpty() ;
        assertThat( targets( "?user=operator&action=LINK_ADDED&result=OK" ) ).hasSize( 3 ) ;
        assertThat( targets( "?user=someone" ) ).isEmpty() ;
        assertThat( targets( "?user=OPER&result=OK,FAILED&detail=" ) ).hasSize( 3 ) ;
        assertThat( targets( "?sort=TARGET" ) ).containsExactly( "Link_1", "Link_2", "Link_3" ) ;
        assertThat( targets( "?sort=TARGET&descending=true&size=2" ) ).containsExactly( "Link_3", "Link_2" ) ;
        for( String sort : List.of( "TIME", "USER", "ACTION", "RESULT", "DETAIL" ) ) {
            assertThat( targets( "?sort=" + sort ) ).as( sort ).hasSize( 3 ) ;
        }
        assertThat( targets( "?from=2099-01-01T00:00:00Z" ) ).isEmpty() ;
        assertThat( targets( "?to=2099-01-01T00:00:00Z&from=2020-01-01T00:00:00Z" ) ).hasSize( 3 ) ;
        assertThat( data( ADMIN, "/Admin/Audit" ).at( "/totalEntries" ).asInt() ).isEqualTo( 3 ) ;
        assertThat( data( ADMIN, "/Admin/Audit/Action" ).at( "/0" ).asString() ).isEqualTo( "LINK_ADDED" ) ;
    }

    // ---------------- Helpers ------------------------------------------------

    private List<String> targets( String query ) throws Exception {
        return data( ADMIN, "/Admin/Audit" + query ).at( "/entries" ).valueStream().map( e -> e.at( "/target" ).asString() ).toList() ;
    }

    private Map<String, Object> link( String name, String url, String access, String healthUrl ) {
        Map<String, Object> link = new HashMap<>( Map.of( "section", "Tests", "name", name, "icon", "x", "color", "#ffffff",
                                                          "url", url, "access", access ) ) ;
        link.put( "healthUrl", healthUrl ) ;
        return link ;
    }

    private long addGrouped( String name, String group, String access, String healthUrl ) throws Exception {
        Map<String, Object> link = link( name, "http://x/", access, healthUrl ) ;
        link.put( "group", group ) ;
        return json( send( ADMIN, "POST", "/Admin/Link", link ) ).at( "/data/id" ).asLong() ;
    }

    private JsonNode groupOfLinks() throws Exception {
        for( JsonNode s : data( GUEST, "/Launchpad" ) ) {
            for( JsonNode e : s.at( "/entries" ) ) {
                if( e.at( "/name" ).asString( "" ).equals( "tools" ) ) return e ;
            }
        }
        throw new AssertionError( "The group isn't shown" ) ;
    }

    /** Every section, entry and tile, as the page sends them. */
    private List<Map<String, Object>> items() throws Exception {
        List<Map<String, Object>> items = new ArrayList<>() ;
        for( JsonNode s : data( ADMIN, "/Admin/Launchpad" ) ) {
            items.add( item( s ) ) ;
            for( JsonNode e : s.at( "/entries" ) ) {
                items.add( item( e ) ) ;
                if( e.at( "/name" ).isNull() ) continue ;
                for( JsonNode t : e.at( "/tiles" ) ) items.add( item( t ) ) ;
            }
        }
        return items ;
    }

    private List<String> columns() throws Exception {
        return data( ADMIN, "/Launchpad" ).valueStream()
                .map( s -> s.at( "/section" ).asString() + " " + s.at( "/column" ).asInt() ).toList() ;
    }

    private Map<String, Object> item( JsonNode n ) {
        return new HashMap<>( Map.of( "key", n.at( "/key" ).asString(), "hidden", n.at( "/hidden" ).asBoolean() ) ) ;
    }

    private List<String> shown( String user ) throws Exception {
        List<String> all = new ArrayList<>() ;
        for( JsonNode s : data( user, "/Launchpad" ) ) {
            for( JsonNode e : s.at( "/entries" ) ) {
                List<String> tiles = e.at( "/tiles" ).valueStream().map( t -> t.at( "/name" ).asString() ).toList() ;
                all.add( s.at( "/section" ).asString() + ": " +
                         ( e.at( "/name" ).isNull() ? tiles.getFirst() : e.at( "/name" ).asString() + tiles ) ) ;
            }
        }
        return all ;
    }

    private String problemOf( String tile ) throws Exception {
        for( JsonNode s : data( GUEST, "/Launchpad" ) ) {
            for( JsonNode e : s.at( "/entries" ) ) {
                JsonNode t = e.at( "/tiles/0" ) ;
                if( t.at( "/name" ).asString().equals( tile ) ) {
                    return t.at( "/problem" ).isNull() ? null : t.at( "/problem" ).asString() ;
                }
            }
        }
        throw new AssertionError( tile + " isn't shown" ) ;
    }

    private JsonNode data( String user, String path ) throws Exception {
        HttpResponse<String> r = send( user, "GET", path, null ) ;
        assertThat( r.statusCode() ).as( r.body() ).isEqualTo( 200 ) ;
        return json( r ).at( "/data" ) ;
    }

    private JsonNode json( HttpResponse<String> r ) {
        return mapper.readTree( r.body() ) ;
    }

    private HttpResponse<String> send( String user, String method, String path, Object body ) throws Exception {
        String root = "http://127.0.0.1:" + port ;
        return client.send( HttpRequest.newBuilder( URI.create( root + "/api/gateway" + path ) )
                .header( "Cookie", "ASTER_SESSION=" + user ).header( "Origin", root )
                .header( "Content-Type", "application/json" )
                .method( method, body == null ? BodyPublishers.noBody()
                                              : BodyPublishers.ofString( mapper.writeValueAsString( body ) ) )
                .build(), BodyHandlers.ofString() ) ;
    }
}
