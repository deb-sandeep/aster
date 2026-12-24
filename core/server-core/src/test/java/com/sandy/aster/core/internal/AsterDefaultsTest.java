package com.sandy.aster.core.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AsterDefaultsTest {

    private final AsterDefaults defaults = new AsterDefaults() ;

    @Test
    void missingSettingsAreNamed() {
        MockEnvironment env = new MockEnvironment() ;
        assertThatThrownBy( () -> run( env ) ).hasMessageContaining( "aster.app-id" ) ;
        env.setProperty( "aster.app-id", "x" ) ;
        assertThatThrownBy( () -> run( env ) ).hasMessageContaining( "aster.home" ) ;
    }

    @Test
    void anApplicationsOwnSettingWins() {
        MockEnvironment env = new MockEnvironment()
                .withProperty( "aster.app-id", "x" )
                .withProperty( "aster.home", "/tmp/a" )
                .withProperty( "logging.logback.rollingpolicy.max-history", "3" ) ;
        run( env ) ;
        assertThat( env.getProperty( "logging.logback.rollingpolicy.max-history" ) ).isEqualTo( "3" ) ;
        assertThat( env.getProperty( "logging.file.name" ) ).isEqualTo( "/tmp/a/logs/x/app.log" ) ;
        assertThat( env.getProperty( "logging.console.enabled" ) ).isEqualTo( "false" ) ;
    }

    @Test
    void releaseIsFoundThroughTheCurrentLink( @TempDir Path home ) throws Exception {
        Path release = Files.createDirectories( home.resolve( "apps/x/releases/1.0.0" ) ) ;
        Path jar = Files.createFile( release.resolve( "app.jar" ) ) ;
        Path link = Files.createSymbolicLink( home.resolve( "current" ), release ) ;
        assertThat( AsterDefaults.isUnder( link.resolve( "app.jar" ), home.resolve( "apps" ) ) ).isTrue() ;
        assertThat( AsterDefaults.isUnder( jar, home.resolve( "other" ) ) ).isFalse() ;
    }

    private void run( MockEnvironment env ) {
        SpringApplication app = new SpringApplication( AsterDefaultsTest.class ) ;
        app.setMainApplicationClass( AsterDefaultsTest.class ) ;
        defaults.postProcessEnvironment( env, app ) ;
    }
}
