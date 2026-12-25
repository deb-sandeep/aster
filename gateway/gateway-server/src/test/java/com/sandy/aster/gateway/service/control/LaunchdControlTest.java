package com.sandy.aster.gateway.service.control;

import com.sandy.aster.gateway.service.control.AppControl.ControlException;
import com.sandy.aster.gateway.service.control.AppControl.Process;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** With a real service of its own, which only sleeps. */
@EnabledOnOs( OS.MAC )
class LaunchdControlTest {

    // Not the prefix of real applications
    private static final String PREFIX = "aster-test." ;
    private static final String ID = "sleeper" ;

    @TempDir Path agents ;
    private LaunchdControl control ;

    @BeforeEach
    void anAgent() throws Exception {
        control = new LaunchdControl( agents, PREFIX ) ;
        Files.writeString( agents.resolve( PREFIX + ID + ".plist" ), """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                <plist version="1.0"><dict>
                  <key>Label</key><string>%s</string>
                  <key>ProgramArguments</key><array><string>/bin/sleep</string><string>300</string></array>
                  <key>RunAtLoad</key><true/>
                  <key>KeepAlive</key><true/>
                  <key>ThrottleInterval</key><integer>1</integer>
                </dict></plist>
                """.formatted( PREFIX + ID ) ) ;
    }

    @AfterEach
    void removeIt() {
        control.stop( ID ) ;
    }

    @Test
    void controlsAService() throws Exception {
        assertThat( read().isLoaded() ).isFalse() ;

        control.start( ID ) ;
        Process first = await( p -> p.pid() != null ) ;
        assertThat( first.isDisabled() ).isFalse() ;
        assertThat( first.runs() ).isEqualTo( 1 ) ;
        assertThat( first.lastExit() ).isNull() ;
        assertThat( first.uptimeSeconds() ).isBetween( 0L, 20L ) ;
        assertThat( first.memoryMb() ).isNotNull() ;
        control.start( ID ) ;
        assertThat( read().pid() ).isEqualTo( first.pid() ) ;

        ProcessHandle.of( first.pid() ).orElseThrow().destroyForcibly() ;
        Process second = await( p -> p.pid() != null && !p.pid().equals( first.pid() ) ) ;
        assertThat( second.runs() ).isEqualTo( 2 ) ;
        assertThat( second.lastExit() ).contains( "Killed" ) ;

        control.restart( ID ) ;
        await( p -> p.pid() != null && !p.pid().equals( second.pid() ) ) ;

        control.stop( ID ) ;
        assertThat( read() ).isEqualTo( new Process( false, true, null, 0, null, null, null ) ) ;
        control.restart( ID ) ;
        assertThat( await( p -> p.pid() != null ).isDisabled() ).isFalse() ;
    }

    @Test
    void refusesWhatIsNotAnApplication() {
        assertThatThrownBy( () -> control.start( "unknown" ) ).isInstanceOf( ControlException.class ) ;
        for( String id : new String[]{ "../x", "a b", "", "a/b", "-k", "a.b" } ) {
            assertThatThrownBy( () -> control.read( id ) ).isInstanceOf( IllegalArgumentException.class ) ;
        }
    }

    private Process read() {
        return control.read( ID ).orElseThrow() ;
    }

    private Process await( Predicate<Process> condition ) throws InterruptedException {
        for( int i = 0; i < 150; i++ ) {
            Process p = read() ;
            if( condition.test( p ) ) return p ;
            Thread.sleep( 100 ) ;
        }
        throw new AssertionError( "Still " + read() ) ;
    }
}
