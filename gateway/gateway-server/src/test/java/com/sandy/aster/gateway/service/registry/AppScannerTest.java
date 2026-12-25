package com.sandy.aster.gateway.service.registry;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.gateway.TestApps;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static com.sandy.aster.gateway.TestApps.manifest;
import static org.assertj.core.api.Assertions.assertThat;

class AppScannerTest {

    @TempDir Path home ;

    private final AppRegistry registry = new AppRegistry() ;
    private TestApps apps ;
    private AppScanner scanner ;

    @BeforeEach
    void setUp() {
        apps = new TestApps( home ) ;
        scanner = newScanner( registry ) ;
    }

    private AppScanner newScanner( AppRegistry registry ) {
        return new AppScanner( registry, new AsterProperties( "gateway", home, null ), 9000, e -> {} ) ;
    }

    private String versionOf( String id ) {
        return registry.find( id ).map( a -> a.manifest().version() ).orElse( null ) ;
    }

    @Test
    void appsComeChangeAndGo() throws Exception {
        scanner.scan() ;
        assertThat( registry.all() ).isEmpty() ;

        apps.release( "a", "1", manifest( "a", 9201 ) ) ;
        scanner.scan() ;
        assertThat( versionOf( "a" ) ).isEqualTo( "1.0.0" ) ;

        apps.release( "a", "2", manifest( "a", 9201 ).replace( "1.0.0", "2.0.0" ) ) ;
        scanner.scan() ;
        assertThat( versionOf( "a" ) ).isEqualTo( "2.0.0" ) ;
        assertThat( registry.find( "a" ).orElseThrow().release().getFileName().toString() ).isEqualTo( "2" ) ;

        apps.switchTo( "a", "1" ) ;
        scanner.scan() ;
        assertThat( versionOf( "a" ) ).isEqualTo( "1.0.0" ) ;

        Files.delete( apps.current( "a" ) ) ;
        scanner.scan() ;
        assertThat( registry.all() ).isEmpty() ;
    }

    @Test
    void aBrokenVersionDoesNotReplaceOneThatWorks() throws Exception {
        apps.release( "a", "1", manifest( "a", 9201 ) ) ;
        apps.release( "b", "1", manifest( "b", 9202 ) ) ;
        scanner.scan() ;

        String[] broken = { "{ oops", manifest( "a", 9201 ).replace( "\"access\"", "\"acess\"" ),
                            manifest( "other", 9201 ), manifest( "a", 9202 ), manifest( "a", 9000 ),
                            manifest( "a", 9201 ).replace( "/Open/**", "/Open/{" ),
                            manifest( "a", 9201 ).replace( "\"id\": \"inner\"", "\"id\": \"missing\"" ) } ;
        for( String json : broken ) {
            Path release = apps.release( "a", "2", json.replace( "1.0.0", "2.0.0" ) ) ;
            scanner.scan() ;
            assertThat( versionOf( "a" ) ).as( json ).isEqualTo( "1.0.0" ) ;
            assertThat( versionOf( "b" ) ).isEqualTo( "1.0.0" ) ;
            Files.delete( release.resolve( "app.json" ) ) ;
        }
        scanner.scan() ;
        assertThat( versionOf( "a" ) ).isEqualTo( "1.0.0" ) ;

        // A new gateway has no last valid version to fall back on
        AppRegistry fresh = new AppRegistry() ;
        newScanner( fresh ).scan() ;
        assertThat( fresh.all() ).extracting( HostedApp::id ).containsExactly( "b" ) ;
    }

    @Test
    void aProblemIsSolvedWithoutTouchingTheManifest() throws Exception {
        Path release = apps.release( "a", "1", manifest( "a", 9201 ) ) ;
        Path index = release.resolve( "ui/main/index.html" ) ;
        Files.delete( index ) ;
        scanner.scan() ;
        assertThat( registry.all() ).isEmpty() ;
        TestApps.write( index, "x" ) ;
        scanner.scan() ;
        assertThat( versionOf( "a" ) ).isEqualTo( "1.0.0" ) ;
    }

    @Test
    void theFirstAppKeepsItsPort() throws Exception {
        apps.release( "m", "1", manifest( "m", 9201 ) ) ;
        scanner.scan() ;
        apps.release( "a", "1", manifest( "a", 9201 ) ) ;
        apps.release( "gateway", "1", manifest( "a", 9203 ) ) ;
        scanner.scan() ;
        assertThat( registry.all() ).extracting( HostedApp::id ).containsExactly( "m" ) ;
        apps.release( "m", "2", manifest( "m", 9202 ) ) ;
        scanner.scan() ;
        scanner.scan() ;
        assertThat( registry.all() ).extracting( HostedApp::id ).containsExactly( "a", "m" ) ;
    }
}
