package com.sandy.aster.gateway.service.control;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.gateway.TestApps;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.control.AppControl.Process;
import com.sandy.aster.gateway.service.control.AppSupervisor.Action;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.registry.HostedApp;
import com.sandy.aster.gateway.service.status.HealthChecker;
import com.sandy.aster.gateway.service.status.HealthChecker.Check;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AppSupervisorTest {

    private final AppRegistry registry = mock() ;
    private final AppControl control = mock() ;
    private final HealthChecker health = mock() ;
    private final AuditService audit = mock() ;

    @TempDir Path home ;
    private AppSupervisor supervisor ;

    @BeforeEach
    void oneApplication() {
        HostedApp app = new HostedApp( Manifest.parse( TestApps.manifest( "demo", 9999 ) ), home, null ) ;
        when( registry.all() ).thenReturn( List.of( app ) ) ;
        when( registry.problems() ).thenReturn( Map.of() ) ;
        supervisor = new AppSupervisor( registry, control, health, audit, new AsterProperties( "gateway", home, null ),
                                        new JsonMapper() ) ;
        process( "gateway", 1, 1000 ) ;
    }

    @Test
    void namesTheState() {
        when( control.read( "demo" ) ).thenReturn( Optional.of( new Process( false, true, null, 0, null, null, null ) ) ) ;
        assertThat( state() ).isEqualTo( AppState.STOPPED ) ;
        when( control.read( "demo" ) ).thenReturn( Optional.of( new Process( false, false, null, 0, null, null, null ) ) ) ;
        assertThat( state() ).isEqualTo( AppState.DOWN ) ;

        process( "demo", 1, 5 ) ;
        assertThat( state() ).isEqualTo( AppState.STARTING ) ;
        // From the process before
        check( Instant.now().minusSeconds( 8 ), 0 ) ;
        assertThat( state() ).isEqualTo( AppState.STARTING ) ;
        check( Instant.now(), 5 ) ;
        assertThat( state() ).isEqualTo( AppState.STARTING ) ;
        check( Instant.now(), 0 ) ;
        assertThat( state() ).isEqualTo( AppState.RUNNING ) ;

        process( "demo", 1, 100 ) ;
        check( Instant.now(), 2 ) ;
        assertThat( state() ).isEqualTo( AppState.RUNNING ) ;
        check( Instant.now(), 3 ) ;
        assertThat( state() ).isEqualTo( AppState.UNHEALTHY ) ;
        assertThat( state() ).isEqualTo( AppState.UNHEALTHY ) ;
        verify( audit, times( 1 ) ).recordEvent( "UNHEALTHY", "demo", "FAILED", null ) ;
        check( Instant.now(), 0 ) ;
        assertThat( state() ).isEqualTo( AppState.RUNNING ) ;
        verify( audit ).recordEvent( "HEALTHY", "demo", "OK", null ) ;
    }

    @Test
    void countsCrashes() {
        check( Instant.now().plusSeconds( 60 ), 0 ) ;
        process( "demo", 4, 100 ) ;
        assertThat( state() ).isEqualTo( AppState.RUNNING ) ;
        process( "demo", 5, 1 ) ;
        assertThat( state() ).isEqualTo( AppState.RUNNING ) ;
        verify( audit, times( 1 ) ).recordEvent( "CRASHED", "demo", "FAILED", "Exit code 3" ) ;
        assertThat( supervisor.last( "demo" ).orElseThrow().lastExit().at() ).isNotNull() ;
        process( "demo", 7, 1 ) ;
        assertThat( state() ).isEqualTo( AppState.CRASHING ) ;

        // Loaded again by a deployment
        process( "demo", 1, 1 ) ;
        state() ;
        when( control.read( "demo" ) ).thenReturn( Optional.of( new Process( false, false, null, 0, null, null, null ) ) ) ;
        state() ;
        process( "demo", 1, 1 ) ;
        state() ;
        verify( audit, times( 2 ) ).recordEvent( eq( "CRASHED" ), any(), any(), any() ) ;
    }

    @Test
    void aRestartIsNotACrash() {
        CountDownLatch gate = new CountDownLatch( 1 ) ;
        doAnswer( i -> {
            gate.await() ;
            process( "demo", 2, 0 ) ;
            return null ;
        } ).when( control ).restart( "demo" ) ;
        process( "demo", 1, 100 ) ;
        state() ;

        supervisor.begin( "demo", Action.RESTART ) ;
        assertThat( state() ).isEqualTo( AppState.STOPPING ) ;
        assertThatThrownBy( () -> supervisor.begin( "demo", Action.STOP ) ).isInstanceOf( ConflictException.class ) ;
        gate.countDown() ;
        for( int i = 0; i < 100 && state() == AppState.STOPPING; i++ ) pause() ;
        assertThat( state() ).isEqualTo( AppState.STARTING ) ;
        verify( audit ).record( "RESTART", "demo", null ) ;
        verify( audit, never() ).recordEvent( any(), any(), any(), any() ) ;
    }

    @Test
    void aFailureIsRecorded() {
        process( "demo", 1, 100 ) ;
        doThrow( new AppControl.ControlException( "It doesn't stop" ) ).when( control ).stop( "demo" ) ;
        supervisor.begin( "demo", Action.STOP ) ;
        verify( audit, timeout( 3000 ) ).recordEvent( "STOP", "demo", "FAILED", "It doesn't stop" ) ;
    }

    @Test
    void refusesWhatCanNotBeDone() throws Exception {
        process( "demo", 1, 100 ) ;
        assertThatThrownBy( () -> supervisor.begin( "other", Action.STOP ) ).isInstanceOf( NotFoundException.class ) ;
        assertThatThrownBy( () -> supervisor.begin( "gateway", Action.STOP ) ).isInstanceOf( ConflictException.class ) ;
        Files.createDirectories( home.resolve( "apps/demo/activating" ) ) ;
        assertThatThrownBy( () -> supervisor.begin( "demo", Action.STOP ) ).hasMessageContaining( "being deployed" ) ;
        when( control.read( "demo" ) ).thenReturn( Optional.empty() ) ;
        assertThatThrownBy( () -> supervisor.begin( "demo", Action.STOP ) ).hasMessageContaining( "can't be controlled" ) ;
        verify( control, never() ).stop( any() ) ;
    }

    @Test
    void showsRefusedManifests() {
        process( "demo", 1, 100 ) ;
        when( registry.problems() ).thenReturn( Map.of( "demo", "Bad 1", "broken", "Bad 2" ) ) ;
        assertThat( supervisor.getAll() ).extracting( AppStatus::id ).containsExactly( "gateway", "demo", "broken" ) ;
        assertThat( supervisor.get( "demo" ).manifestProblem() ).isEqualTo( "Bad 1" ) ;
        assertThat( supervisor.get( "broken" ).state() ).isEqualTo( AppState.INVALID ) ;
    }

    private AppState state() {
        return supervisor.get( "demo" ).state() ;
    }

    private void process( String id, int runs, long uptime ) {
        when( control.read( id ) ).thenReturn( Optional.of(
                new Process( true, false, 42, runs, runs == 1 ? null : "Exit code 3", uptime, 300 ) ) ) ;
    }

    private void check( Instant at, int failures ) {
        when( health.last( "demo" ) ).thenReturn( Optional.of( new Check( at, failures ) ) ) ;
    }

    private void pause() {
        try {
            Thread.sleep( 20 ) ;
        }
        catch( InterruptedException e ) {
            throw new IllegalStateException( e ) ;
        }
    }
}
