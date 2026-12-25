package com.sandy.aster.gateway.service.control;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.control.AppControl.Process;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.registry.HostedApp;
import com.sandy.aster.gateway.service.session.UserRoles;
import com.sandy.aster.gateway.service.status.HealthChecker;
import com.sandy.aster.gateway.service.status.HealthChecker.Check;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Watches every application, notices crashes, and carries out what an admin asks for. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppSupervisor {

    public enum Action { START, STOP, RESTART }

    private static final String GATEWAY = UserRoles.GATEWAY ;
    private static final long START_SECONDS = 60 ;
    private static final int UNHEALTHY_AFTER = 3 ;
    private static final int CRASHING_AFTER = 3 ;
    private static final Duration CRASHING_WITHIN = Duration.ofMinutes( 10 ) ;
    // Time for the answer to reach the browser
    private static final long OWN_RESTART_DELAY_MS = 500 ;

    /** What was seen of one application, to be compared with the next look. */
    private static class Seen {
        int runs = -1 ;
        Instant lastExitAt ;
        AppState state ;
        final List<Instant> crashes = new ArrayList<>() ;
    }

    private final AppRegistry registry ;
    private final AppControl control ;
    private final HealthChecker health ;
    private final AuditService audit ;
    private final AsterProperties aster ;
    private final ObjectMapper mapper ;

    private final Map<String, Seen> seen = new HashMap<>() ;
    private final Map<String, Action> underWay = new ConcurrentHashMap<>() ;
    private volatile Map<String, AppStatus> statuses = Map.of() ;

    // ---------------- State --------------------------------------------------

    /** As of a few seconds ago. */
    public Optional<AppStatus> last( String id ) {
        return Optional.ofNullable( statuses.get( id ) ) ;
    }

    /** The gateway first, then the applications by ID. */
    public List<AppStatus> getAll() {
        refresh() ;
        return List.copyOf( statuses.values() ) ;
    }

    public AppStatus get( String id ) {
        refresh() ;
        return last( id ).orElseThrow( () -> new NotFoundException( "Application " + id + " not found" ) ) ;
    }

    @Scheduled( fixedDelay = 5000, initialDelay = 1000 )
    public synchronized void refresh() {
        Map<String, AppStatus> next = new LinkedHashMap<>() ;
        next.put( GATEWAY, readGateway() ) ;
        Map<String, String> problems = registry.problems() ;
        registry.all().forEach( app -> next.put( app.id(), read( app, problems.get( app.id() ) ) ) ) ;
        // Those that never had a valid manifest
        problems.keySet().stream().sorted().forEach( id -> next.computeIfAbsent( id, i -> new AppStatus(
                i, i, null, AppState.INVALID, problems.get( i ), false, null, null, null, null ) ) ) ;

        seen.keySet().retainAll( next.keySet() ) ;
        // Not Map.copyOf, which would lose the order
        statuses = Collections.unmodifiableMap( next ) ;
    }

    private AppStatus readGateway() {
        Optional<Process> p = control.read( GATEWAY ) ;
        return status( GATEWAY, "Gateway", gatewayVersion(), underWay.containsKey( GATEWAY ) ? AppState.STOPPING : AppState.RUNNING,
                       null, p.filter( Process::isLoaded ).isPresent(), p.orElse( null ), null ) ;
    }

    private AppStatus read( HostedApp app, String problem ) {
        Manifest m = app.manifest() ;
        if( m.server() == null ) {
            return status( app.id(), m.name(), m.version(), null, problem, false, null, null ) ;
        }
        Seen s = seen.computeIfAbsent( app.id(), i -> new Seen() ) ;
        Process p = control.read( app.id() ).orElse( null ) ;
        Check check = health.last( app.id() ).orElse( null ) ;
        AppState state = p == null ? withoutProcess( check ) : stateOf( app.id(), p, check, s ) ;
        recordChange( app.id(), s.state, state ) ;
        s.state = state ;
        return status( app.id(), m.name(), m.version(), state, problem, p != null, p, s.lastExitAt ) ;
    }

    private AppStatus status( String id, String name, String version, AppState state, String problem,
                              boolean canControl, Process p, Instant lastExitAt ) {
        if( p == null ) return new AppStatus( id, name, version, state, problem, canControl, null, null, null, null ) ;
        return new AppStatus( id, name, version, state, problem, canControl, p.pid(), p.uptimeSeconds(), p.memoryMb(),
                              p.lastExit() == null ? null : new AppStatus.Exit( p.lastExit(), lastExitAt ) ) ;
    }

    // In development only its health is known
    private AppState withoutProcess( Check check ) {
        return check == null ? AppState.STARTING : check.isOk() ? AppState.RUNNING : AppState.DOWN ;
    }

    private AppState stateOf( String id, Process p, Check check, Seen s ) {
        Instant now = Instant.now() ;
        Action action = underWay.get( id ) ;
        if( action != null ) {
            // Starts that were asked for aren't crashes
            s.runs = -1 ;
            return action == Action.START ? AppState.STARTING : AppState.STOPPING ;
        }

        // From 0 to 1 is the first start
        if( s.runs > 0 && p.runs() > s.runs ) {
            s.lastExitAt = now ;
            for( int i = s.runs; i < p.runs(); i++ ) s.crashes.add( now ) ;
            log.warn( "{} ended unexpectedly: {}", id, p.lastExit() ) ;
            audit.recordEvent( "CRASHED", id, AuditService.FAILED, p.lastExit() ) ;
        }
        s.runs = p.isLoaded() ? p.runs() : -1 ;
        s.crashes.removeIf( c -> c.plus( CRASHING_WITHIN ).isBefore( now ) ) ;

        if( !p.isLoaded() ) return p.isDisabled() ? AppState.STOPPED : AppState.DOWN ;
        if( s.crashes.size() >= CRASHING_AFTER ) return AppState.CRASHING ;
        if( p.pid() == null ) return AppState.DOWN ;

        // A check from before this process started says nothing about it
        Check own = check == null || check.at().isBefore( now.minusSeconds( p.uptimeSeconds() ) ) ? null : check ;
        if( own != null && own.isOk() ) return AppState.RUNNING ;
        if( own == null || p.uptimeSeconds() < START_SECONDS ) return AppState.STARTING ;
        return own.failures() < UNHEALTHY_AFTER ? AppState.RUNNING : AppState.UNHEALTHY ;
    }

    private void recordChange( String id, AppState before, AppState now ) {
        if( before == now || before == null ) return ;
        if( now == AppState.UNHEALTHY ) audit.recordEvent( "UNHEALTHY", id, AuditService.FAILED, null ) ;
        if( before == AppState.UNHEALTHY && now == AppState.RUNNING ) {
            audit.recordEvent( "HEALTHY", id, AuditService.OK, null ) ;
        }
    }

    public String gatewayVersion() {
        Path file = aster.home().resolve( "apps" ).resolve( GATEWAY ).resolve( "current/release.json" ) ;
        try {
            return Files.exists( file ) ? mapper.readTree( Files.readString( file ) ).path( "version" ).asString( "" )
                                        : "development" ;
        }
        catch( IOException | JacksonException e ) {
            log.warn( "Can't read {}", file, e ) ;
            return "" ;
        }
    }

    // ---------------- Actions ------------------------------------------------

    /** Begins it. The state tells when it is done. */
    public void begin( String id, Action action ) {
        AppStatus status = get( id ) ;
        if( !status.canControl() ) throw new ConflictException( status.name() + " can't be controlled here" ) ;
        if( id.equals( GATEWAY ) && action != Action.RESTART ) {
            throw new ConflictException( "The gateway can only be restarted: nothing could start it again" ) ;
        }
        if( Files.exists( aster.home().resolve( "apps" ).resolve( id ).resolve( "activating" ) ) ) {
            throw new ConflictException( status.name() + " is being deployed" ) ;
        }
        if( underWay.putIfAbsent( id, action ) != null ) {
            throw new ConflictException( status.name() + " is already starting or stopping" ) ;
        }

        try {
            audit.record( action.name(), id, null ) ;
        }
        catch( RuntimeException e ) {
            underWay.remove( id ) ;
            throw e ;
        }
        Thread.ofPlatform().name( action + "-" + id ).start( () -> perform( id, action ) ) ;
        refresh() ;
    }

    private void perform( String id, Action action ) {
        try {
            if( id.equals( GATEWAY ) ) Thread.sleep( OWN_RESTART_DELAY_MS ) ;
            switch( action ) {
                case START   -> control.start( id ) ;
                case STOP    -> control.stop( id ) ;
                case RESTART -> control.restart( id ) ;
            }
        }
        catch( InterruptedException e ) {
            Thread.currentThread().interrupt() ;
        }
        catch( RuntimeException e ) {
            log.error( "{} of {} failed", action, id, e ) ;
            audit.recordEvent( action.name(), id, AuditService.FAILED, e.getMessage() ) ;
        }
        finally {
            synchronized( this ) {
                // The count goes on from here, since this start was asked for
                Seen s = seen.computeIfAbsent( id, i -> new Seen() ) ;
                s.runs = -1 ;
                s.crashes.clear() ;
                underWay.remove( id ) ;
                refresh() ;
            }
        }
    }
}
