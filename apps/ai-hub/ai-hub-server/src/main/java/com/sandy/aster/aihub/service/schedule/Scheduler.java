package com.sandy.aster.aihub.service.schedule;

import com.sandy.aster.aihub.dao.JobDao;
import com.sandy.aster.aihub.dao.SetupDao;
import com.sandy.aster.aihub.dao.SetupDao.HoldRow;
import com.sandy.aster.aihub.dao.UsageDao;
import com.sandy.aster.aihub.service.HubSettings;
import com.sandy.aster.aihub.service.audit.AuditGuard;
import com.sandy.aster.aihub.service.limit.RateWindow;
import com.sandy.aster.aihub.service.provider.CallFailedException;
import com.sandy.aster.aihub.service.routing.FailureKind;
import com.sandy.aster.aihub.service.routing.Progress;
import com.sandy.aster.aihub.service.routing.Route;
import com.sandy.aster.aihub.service.routing.Router;
import com.sandy.aster.aihub.service.schedule.Holds.Hold;
import com.sandy.aster.aihub.service.schedule.LiveView.EndView;
import com.sandy.aster.aihub.service.schedule.LiveView.GatewayView;
import com.sandy.aster.aihub.service.schedule.LiveView.HoldView;
import com.sandy.aster.aihub.service.schedule.LiveView.MinuteView;
import com.sandy.aster.aihub.service.schedule.LiveView.ModelView;
import com.sandy.aster.aihub.service.schedule.LiveView.RunView;
import com.sandy.aster.aihub.service.schedule.LiveView.StepView;
import com.sandy.aster.aihub.service.schedule.LiveView.WaitView;
import com.sandy.aster.aihub.service.setup.AppSetup.ModelUse;
import com.sandy.aster.aihub.service.setup.CentralSetup;
import com.sandy.aster.aihub.service.setup.CentralSetup.Gateway;
import com.sandy.aster.aihub.service.setup.CentralSetup.Model;
import com.sandy.aster.aihub.service.setup.Routes;
import com.sandy.aster.aihub.service.setup.SetupService;
import com.sandy.aster.aihub.service.setup.SetupSet;
import com.sandy.aster.aihub.service.setup.SetupSet.App;
import com.sandy.aster.aihub.service.setup.Tier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

import static com.sandy.aster.aihub.service.setup.Tier.*;

/**
 * Brings jobs and models together, as late as possible: when a model is
 * free, it takes the next job that may run on it. Nothing slow happens under
 * its lock. Files, the database and the network are left to the workers.
 */
@Slf4j
@Component
public class Scheduler implements SmartLifecycle, SmartInitializingSingleton {

    private static final int SHOWN_WAITING = 50 ;
    private static final int SHOWN_ENDED = 40 ;
    private static final int SHOWN_MINUTES = 60 ;
    private static final Duration DEFAULT_WAIT = Duration.ofMinutes( 1 ) ;
    // How long what an operator must repair is left alone
    private static final Duration OPERATOR_WAIT = Duration.ofMinutes( 10 ) ;

    private final SetupService setup ;
    private final JobDao jobDao ;
    private final SetupDao setupDao ;
    private final UsageDao usageDao ;
    private final AuditGuard guard ;
    private final HubSettings settings ;
    private final Worker worker ;
    private final TransactionTemplate tx ;
    private final Clock clock ;

    private final ReentrantLock lock = new ReentrantLock() ;
    private final Condition work = lock.newCondition() ;

    // All below is guarded by the lock
    private final Map<Long, LiveJob> waiting = new LinkedHashMap<>() ;
    private final Map<Long, Assignment> running = new LinkedHashMap<>() ;
    // Over, but not stored yet. Callers still wait for them
    private final Map<Long, LiveJob> ending = new HashMap<>() ;
    private final Map<String, RateWindow> windows = new HashMap<>() ;
    private final Map<String, Integer> sentToday = new HashMap<>() ;
    private final Map<Long, Long> lastServed = new HashMap<>() ;
    private final Map<String, Double> averageMs = new HashMap<>() ;
    private final Deque<EndView> ended = new ArrayDeque<>() ;
    private final Deque<MinuteView> minutes = new ArrayDeque<>() ;
    private final Holds holds = new Holds() ;
    private Budgets budgets ;
    private long served ;
    private long version ;

    private volatile boolean active ;
    private Thread thread ;

    public Scheduler( SetupService setup, JobDao jobDao, SetupDao setupDao, UsageDao usageDao, AuditGuard guard, HubSettings settings,
                      Worker worker, TransactionTemplate tx, Clock clock ) {
        this.setup = setup ;
        this.jobDao = jobDao ;
        this.setupDao = setupDao ;
        this.usageDao = usageDao ;
        this.guard = guard ;
        this.settings = settings ;
        this.worker = worker ;
        this.tx = tx ;
        this.clock = clock ;
    }

    // ---- Life ----

    /** Before the web server starts, so that no new job can be mixed up with the old ones. */
    @Override public void afterSingletonsInstantiated() { restore() ; }

    @Override
    public void start() {
        guard.check() ;
        setup.onChange( this::wake ) ;
        guard.onChange( this::wake ) ;
        active = true ;
        thread = Thread.ofPlatform().name( "scheduler" ).daemon().start( this::loop ) ;
    }

    /** Ends the wait of every caller, so that the web server can stop. Jobs go on after the restart. */
    @Override
    public void stop() {
        active = false ;
        thread.interrupt() ;
        locked( () -> {
            List<LiveJob> open = new ArrayList<>( waiting.values() ) ;
            running.values().forEach( a -> open.add( a.job ) ) ;
            open.addAll( ending.values() ) ;
            open.forEach( j -> j.ended.completeExceptionally( new InterruptedException() ) ) ;
            return null ;
        } ) ;
        worker.stop() ;
    }

    @Override public boolean isRunning() { return active ; }

    // Before the web server, which waits for open requests
    @Override public int getPhase() { return Integer.MAX_VALUE ; }

    private void restore() {
        int cutOff = jobDao.interruptAttempts() ;
        Instant now = clock.instant() ;
        Instant midnight = now.truncatedTo( ChronoUnit.DAYS ) ;
        LocalDate today = LocalDate.now( clock ) ;
        lock.lock() ;
        try {
            jobDao.sentSince( midnight, "model" ).forEach( s -> sentToday.put( Holds.model( s.key() ), s.count() ) ) ;
            jobDao.sentSince( midnight, "gateway" ).forEach( s -> sentToday.put( Holds.gateway( s.key() ), s.count() ) ) ;
            jobDao.sentSince( midnight, "app" ).forEach( s -> sentToday.put( "app:" + s.key(), s.count() ) ) ;
            holds.load( setupDao.holds() ) ;
            budgets = new Budgets( today ) ;
            budgets.load( spentSince( today ), spentSince( today.withDayOfMonth( 1 ) ) ) ;
            for( JobDao.JobRow row : jobDao.findOpen() ) {
                LiveJob job = new LiveJob( row, worker.hasImages( row ) ) ;
                for( JobDao.AttemptRow a : jobDao.attemptsOf( row.id() ) ) {
                    job.tried( a.model(), a.failureKind() == null ? null : FailureKind.valueOf( a.failureKind() ), a.failure() ) ;
                }
                waiting.put( job.id, job ) ;
            }
            if( !waiting.isEmpty() ) log.info( "{} jobs go on, {} attempts were cut off", waiting.size(), cutOff ) ;
        }
        finally {
            lock.unlock() ;
        }
    }

    private Map<Long, BigDecimal> spentSince( LocalDate day ) {
        Map<Long, BigDecimal> spent = new HashMap<>() ;
        jobDao.spentSince( day.atStartOfDay( clock.getZone() ).toInstant() ).forEach( s -> spent.merge( s.appId(), s.cost(), BigDecimal::add ) ) ;
        Map<String, Long> ids = setup.current().getApps().values().stream().collect( Collectors.toMap( App::name, App::id ) ) ;
        usageDao.prunedCosts( day ).stream().filter( l -> ids.containsKey( l.app() ) )
                .forEach( l -> spent.merge( ids.get( l.app() ), l.cost(), BigDecimal::add ) ) ;
        return spent ;
    }

    private void loop() {
        while( active ) {
            try {
                List<Runnable> todo ;
                List<HoldRow> changedHolds ;
                lock.lockInterruptibly() ;
                try {
                    todo = decide() ;
                    // Once a second anyway, for what becomes free by time alone
                    if( todo.isEmpty() ) work.await( 1, TimeUnit.SECONDS ) ;
                    changedHolds = holds.takeChanges() ;
                }
                finally {
                    lock.unlock() ;
                }
                todo.forEach( Runnable::run ) ;
                if( changedHolds != null ) tx.executeWithoutResult( s -> setupDao.replaceHolds( changedHolds ) ) ;
            }
            catch( InterruptedException e ) {
                return ;
            }
            catch( RuntimeException e ) {
                log.error( "Scheduling failed", e ) ;
                if( !pause() ) return ;
            }
        }
    }

    private static boolean pause() {
        try {
            Thread.sleep( 1000 ) ;
            return true ;
        }
        catch( InterruptedException e ) {
            return false ;
        }
    }

    // ---- From outside ----

    /** @return How many jobs of the application wait */
    public int waitingOf( long appId ) {
        return locked( () -> (int)waiting.values().stream().filter( j -> j.appId == appId ).count() ) ;
    }

    public void add( LiveJob job ) {
        locked( () -> {
            waiting.put( job.id, job ) ;
            touch() ;
            return null ;
        } ) ;
    }

    /** @return Empty if the job has ended */
    public Optional<LiveJob> find( long jobId ) {
        return locked( () -> {
            Assignment a = running.get( jobId ) ;
            if( a != null ) return Optional.of( a.job ) ;
            LiveJob job = waiting.get( jobId ) ;
            return Optional.ofNullable( job == null ? ending.get( jobId ) : job ) ;
        } ) ;
    }

    public boolean isRunning( long jobId ) { return locked( () -> running.containsKey( jobId ) ) ; }

    /** @return False if it had ended */
    public boolean cancel( long jobId ) {
        return locked( () -> {
            Assignment a = running.get( jobId ) ;
            if( a != null ) {
                // The worker ends it, when the attempt is stored
                a.job.cancelled = true ;
                if( a.exchange != null ) a.exchange.cancel( true ) ;
                return true ;
            }
            LiveJob job = waiting.remove( jobId ) ;
            if( job == null ) return false ;
            ending.put( jobId, job ) ;
            touch() ;
            worker.end( job, "CANCELLED", null, null, this::hasEnded ) ;
            return true ;
        } ) ;
    }

    /** Breaks off the attempt. The job goes on as after a timeout. */
    public boolean terminate( long jobId ) {
        return locked( () -> {
            Assignment a = running.get( jobId ) ;
            if( a == null || a.exchange == null ) return false ;
            a.terminated = true ;
            a.exchange.cancel( true ) ;
            return true ;
        } ) ;
    }

    /** Sends the jobs of a model on to its fallbacks, or ends that. */
    public void passThrough( String model, boolean on, String user ) {
        locked( () -> {
            if( on ) holds.put( Holds.passthrough( model ), new Hold( FailureKind.PASSTHROUGH, "Passed through by " + user, null ) ) ;
            else holds.remove( Holds.passthrough( model ) ) ;
            touch() ;
            return null ;
        } ) ;
    }

    /** Ends every other hold of a model and its gateway, such as after a repair. */
    public void release( String model ) {
        locked( () -> {
            Model m = setup.current().getCentral().models().get( model ) ;
            holds.remove( Holds.model( model ) ) ;
            if( m != null ) {
                holds.remove( Holds.gateway( m.gateway() ) ) ;
                holds.remove( Holds.tier( m.gateway(), setup.current().getCentral().tierOf( model ) ) ) ;
            }
            touch() ;
            return null ;
        } ) ;
    }

    /** A gateway that was away has answered. */
    public void isBack( String gateway ) {
        locked( () -> {
            Hold h = holds.get( Holds.gateway( gateway ) ) ;
            if( h != null && h.kind() == FailureKind.UNREACHABLE ) holds.remove( Holds.gateway( gateway ) ) ;
            touch() ;
            return null ;
        } ) ;
    }

    public BigDecimal spentToday( long appId ) { return locked( () -> budgets.today( appId ) ) ; }

    public BigDecimal spentThisMonth( long appId ) { return locked( () -> budgets.month( appId ) ) ; }

    /** Changes whenever the view does. */
    public long version() { return locked( () -> version ) ; }

    private void wake() { locked( () -> { touch() ; return null ; } ) ; }

    private void touch() {
        version++ ;
        work.signalAll() ;
    }

    private interface Locked<T> { T get() ; }

    private <T> T locked( Locked<T> action ) {
        lock.lock() ;
        try {
            return action.get() ;
        }
        finally {
            lock.unlock() ;
        }
    }

    // ---- Deciding ----

    private List<Runnable> decide() {
        List<Runnable> todo = new ArrayList<>() ;
        if( !active || guard.problem() != null ) return todo ;
        Instant now = clock.instant() ;
        budgets.roll( LocalDate.now( clock ) ) ;
        if( holds.expire( now ) ) version++ ;
        SetupSet set = setup.current() ;
        endHopeless( set, now, todo ) ;
        for( String model : set.getCentral().models().keySet() ) {
            while( canSend( set.getCentral(), model, now ) ) {
                Assignment next = nextFor( set, model, now ) ;
                if( next == null ) break ;
                start( next, now ) ;
                todo.add( () -> worker.begin( next, this::hasFinished, this::hasEnded ) ) ;
            }
        }
        return todo ;
    }

    /** Ends jobs that no model is left for. */
    private void endHopeless( SetupSet set, Instant now, List<Runnable> todo ) {
        for( LiveJob job : List.copyOf( waiting.values() ) ) {
            Optional<Route> route = set.routeOf( job.appId, job.root, job.images ) ;
            if( !job.cancelled && route.isPresent() && new Router( route.get(), progress( job, now ), m -> null ).hasFuture() ) continue ;
            waiting.remove( job.id ) ;
            ending.put( job.id, job ) ;
            version++ ;
            if( job.cancelled ) {
                todo.add( () -> worker.end( job, "CANCELLED", null, null, this::hasEnded ) ) ;
                continue ;
            }
            String kind = job.lastKind == null ? "other" : Optional.ofNullable( job.lastKind.guard() ).orElse( "other" ) ;
            String reason = job.lastFailure == null ? "No model is left that may answer it" : job.lastFailure ;
            todo.add( () -> worker.end( job, "FAILED", kind, reason, this::hasEnded ) ) ;
        }
    }

    private boolean canSend( CentralSetup central, String name, Instant now ) {
        Model model = central.models().get( name ) ;
        Gateway gateway = central.gateways().get( model.gateway() ) ;
        if( !model.enabled() || !gateway.enabled() ) return false ;
        long onGateway = running.values().stream().filter( a -> a.definition.gateway().equals( model.gateway() ) ).count() ;
        long onModel = running.values().stream().filter( a -> a.model.equals( name ) ).count() ;
        if( gateway.maxParallel() > 0 && onGateway >= gateway.maxParallel() ) return false ;
        if( model.maxParallel() > 0 && onModel >= model.maxParallel() ) return false ;
        // Who was away gets one request at a time until one is answered
        if( holds.get( Holds.gateway( model.gateway() ) ) != null && onGateway > 0 ) return false ;
        long ms = now.toEpochMilli() ;
        return window( Holds.gateway( model.gateway() ), ms ).nextAt( ms, gateway.rpm() ) <= ms
               && window( Holds.model( name ), ms ).nextAt( ms, model.rpm() ) <= ms ;
    }

    private Assignment nextFor( SetupSet set, String name, Instant now ) {
        LiveJob best = null ;
        String why = null ;
        Comparator<LiveJob> order = Comparator.<LiveJob>comparingInt( j -> j.due.ordinal() )
                .thenComparingLong( j -> lastServed.getOrDefault( j.appId, 0L ) ).thenComparingLong( j -> j.id ) ;
        for( LiveJob job : waiting.values() ) {
            if( job.isPaused( now ) || best != null && order.compare( job, best ) >= 0 ) continue ;
            App app = set.getApps().get( job.appId ) ;
            if( !app.enabled() || !hasShare( set, app, name, now ) ) continue ;
            Optional<Route> route = set.routeOf( job.appId, job.root, job.images ) ;
            if( route.isEmpty() ) continue ;
            Optional<String> reason = new Router( route.get(), progress( job, now ), m -> holdOf( set, app, m, now ) ).reasonFor( name ) ;
            if( reason.isEmpty() ) continue ;
            best = job ;
            why = reason.get() ;
        }
        if( best == null ) return null ;
        CentralSetup central = set.getCentral() ;
        Model model = central.models().get( name ) ;
        ModelUse use = Routes.useOf( name, set.getApps().get( best.appId ).setup(), central ) ;
        return new Assignment( best, best.attempts + 1, name, model, central.gateways().get( model.gateway() ), set.keyOf( model.gateway() ),
                               use, central.tierOf( name ), why, now ) ;
    }

    private boolean hasShare( SetupSet set, App app, String model, Instant now ) {
        ModelUse use = Routes.useOf( model, app.setup(), set.getCentral() ) ;
        if( use == null ) return false ;
        long ms = now.toEpochMilli() ;
        return running.values().stream().filter( a -> a.job.appId == app.id() && a.model.equals( model ) ).count() < use.maxParallel()
               && window( appKey( app.id(), model ), ms ).nextAt( ms, use.rpm() ) <= ms ;
    }

    /** Why an application can't use a model now. Null if it can, or if the model is only busy. */
    private FailureKind holdOf( SetupSet set, App app, String name, Instant now ) {
        CentralSetup central = set.getCentral() ;
        Model model = central.models().get( name ) ;
        Tier tier = central.tierOf( name ) ;
        if( holds.get( Holds.passthrough( name ) ) != null ) return FailureKind.PASSTHROUGH ;
        for( String target : List.of( Holds.gateway( model.gateway() ), Holds.tier( model.gateway(), tier ), Holds.model( name ) ) ) {
            Hold h = holds.get( target ) ;
            if( h != null && ( h.until() == null || h.until().isAfter( now ) ) ) return h.kind() ;
        }
        // Somebody is trying whether it is back
        if( holds.get( Holds.gateway( model.gateway() ) ) != null
            && running.values().stream().anyMatch( a -> a.definition.gateway().equals( model.gateway() ) ) ) return FailureKind.UNREACHABLE ;
        long ms = now.toEpochMilli() ;
        ModelUse use = Routes.useOf( name, app.setup(), central ) ;
        if( window( Holds.model( name ), ms ).isDayUsedUp( ms, model.rpd() )
            || window( Holds.gateway( model.gateway() ), ms ).isDayUsedUp( ms, central.gateways().get( model.gateway() ).rpd() )
            || use != null && window( appKey( app.id(), name ), ms ).isDayUsedUp( ms, use.rpd() ) ) return FailureKind.RATE_LIMITED_RPD ;
        return tier == Tier.PAID && budgets.isSpent( app.id(), app.bounds() ) ? FailureKind.BUDGET : null ;
    }

    private void start( Assignment a, Instant now ) {
        long ms = now.toEpochMilli() ;
        waiting.remove( a.job.id ) ;
        running.put( a.job.id, a ) ;
        a.job.attempts = a.number ;
        lastServed.put( a.job.appId, ++served ) ;
        window( Holds.model( a.model ), ms ).record( ms ) ;
        window( Holds.gateway( a.definition.gateway() ), ms ).record( ms ) ;
        window( appKey( a.job.appId, a.model ), ms ).record( ms ) ;
        count( now, a.tier, false ) ;
        version++ ;
    }

    private Progress progress( LiveJob job, Instant now ) {
        return job.progress( now, settings.getPayHoursBeforeMidnight() ) ;
    }

    private RateWindow window( String key, long now ) {
        return windows.computeIfAbsent( key, k -> new RateWindow( now, sentToday.getOrDefault( k, 0 ) ) ) ;
    }

    private static String appKey( long appId, String model ) { return "app:" + appId + "/" + model ; }

    // ---- From the workers ----

    /**
     * An attempt has ended, and is stored.
     *
     * @param outcome Null if it couldn't even be stored, so nothing was sent
     * @return True if the job has ended with it
     */
    private boolean hasFinished( Assignment a, Outcome outcome ) {
        return locked( () -> {
            running.remove( a.job.id ) ;
            Instant now = clock.instant() ;
            LiveJob job = a.job ;
            if( outcome == null ) {
                job.attempts-- ;
                waiting.put( job.id, job ) ;
                touch() ;
                return false ;
            }
            budgets.add( job.appId, outcome.cost() ) ;
            CallFailedException failure = outcome.failure() ;
            if( failure == null || failure.getKind() != FailureKind.UNREACHABLE ) answered( a ) ;
            if( failure == null ) {
                job.steps.add( new LiveJob.Step( a.model, "OK" ) ) ;
                averageMs.merge( a.model, (double)outcome.elapsedMs(), ( old, ms ) -> old * 0.8 + ms * 0.2 ) ;
                ending.put( job.id, job ) ;
                touch() ;
                return true ;
            }
            job.tried( a.model, failure.getKind(), failure.getMessage() ) ;
            holdBack( a, failure, now ) ;
            count( now, a.tier, true ) ;
            if( job.cancelled ) ending.put( job.id, job ) ;
            else {
                job.waitingSince = now ;
                job.pauseAfter( failure.getKind(), a.model, now ) ;
                waiting.put( job.id, job ) ;
            }
            touch() ;
            return job.cancelled ;
        } ) ;
    }

    private void answered( Assignment a ) {
        Hold h = holds.get( Holds.gateway( a.definition.gateway() ) ) ;
        if( h != null && h.kind() == FailureKind.UNREACHABLE ) holds.remove( Holds.gateway( a.definition.gateway() ) ) ;
    }

    private void holdBack( Assignment a, CallFailedException f, Instant now ) {
        String gateway = a.definition.gateway() ;
        if( f.getKind() == FailureKind.UNREACHABLE ) {
            holds.put( Holds.gateway( gateway ), new Hold( f.getKind(), f.getMessage(), now.plusSeconds( a.gateway.cooldownSeconds() ) ) ) ;
            return ;
        }
        if( f.getScope() == null ) return ;
        String target = switch( f.getScope() ) {
            case MODEL -> Holds.model( a.model ) ;
            case TIER, TIER_FOR_THE_DAY -> Holds.tier( gateway, a.tier ) ;
            case GATEWAY -> Holds.gateway( gateway ) ;
        } ;
        Instant until = f.getRetryAfter() != null ? now.plus( f.getRetryAfter().compareTo( Duration.ofSeconds( 1 ) ) < 0 ? Duration.ofSeconds( 1 ) : f.getRetryAfter() )
                      : f.isNeedsOperator() ? now.plus( OPERATOR_WAIT )
                      : f.getScope() == CallFailedException.Scope.TIER_FOR_THE_DAY ? Instant.ofEpochMilli( RateWindow.nextDay( now.toEpochMilli() ) )
                      : now.plus( DEFAULT_WAIT ) ;
        holds.put( target, new Hold( f.getKind(), f.getMessage(), until ) ) ;
    }

    /** The job is over, and stored. Also for answers from the cache, which never were here. */
    public void hasEnded( LiveJob job, String state, String model, String tier, boolean fromCache, Integer tokens, BigDecimal cost ) {
        locked( () -> {
            ending.remove( job.id ) ;
            Instant now = clock.instant() ;
            ended.addFirst( new EndView( job.id, now, job.appName, job.root, job.purpose, state, model, tier, fromCache,
                                         Duration.between( job.createdAt, now ).toMillis(), tokens, cost,
                                         job.steps.stream().map( s -> new StepView( s.model(), s.outcome() ) ).limit( 10 ).toList() ) ) ;
            if( ended.size() > SHOWN_ENDED ) ended.removeLast() ;
            touch() ;
            return null ;
        } ) ;
        job.ended.complete( null ) ;
    }

    // ---- Showing ----

    private void count( Instant now, Tier tier, boolean failed ) {
        Instant minute = now.truncatedTo( ChronoUnit.MINUTES ) ;
        MinuteView last = minutes.peekLast() ;
        MinuteView m = last != null && last.minute().equals( minute ) ? minutes.removeLast() : new MinuteView( minute, 0, 0, 0, 0 ) ;
        if( failed ) m = new MinuteView( minute, m.onLocal(), m.free(), m.paid(), m.failed() + 1 ) ;
        else m = new MinuteView( minute, m.onLocal() + ( tier == LOCAL ? 1 : 0 ), m.free() + ( tier == Tier.FREE ? 1 : 0 ),
                                 m.paid() + ( tier == Tier.PAID ? 1 : 0 ), m.failed() ) ;
        minutes.addLast( m ) ;
        while( minutes.peekFirst().minute().isBefore( minute.minus( SHOWN_MINUTES, ChronoUnit.MINUTES ) ) ) minutes.removeFirst() ;
    }

    public LiveView view() {
        return locked( () -> {
            Instant now = clock.instant() ;
            SetupSet set = setup.current() ;
            CentralSetup central = set.getCentral() ;
            Map<Long, String> targets = new HashMap<>() ;
            for( LiveJob j : waiting.values() ) targets.put( j.id, targetOf( set, j, now ) ) ;
            List<GatewayView> gateways = central.gateways().entrySet().stream().map( e -> new GatewayView( e.getKey(), e.getValue().enabled(),
                    (int)running.values().stream().filter( a -> a.definition.gateway().equals( e.getKey() ) ).count(), e.getValue().maxParallel(),
                    viewOf( holds.get( Holds.gateway( e.getKey() ) ) ) ) ).toList() ;
            List<ModelView> models = central.models().keySet().stream().map( m -> modelView( central, m, targets, now ) ).toList() ;
            List<RunView> run = running.values().stream().map( a -> new RunView( a.job.id, a.job.appName, a.job.root, a.job.purpose, a.model,
                    a.tier.name(), a.number, a.startedAt ) ).toList() ;
            List<WaitView> wait = waiting.values().stream().sorted( Comparator.<LiveJob>comparingInt( j -> j.due.ordinal() ).thenComparingLong( j -> j.id ) )
                    .limit( SHOWN_WAITING ).map( j -> waitView( set, j, targets.get( j.id ), now ) ).toList() ;
            return new LiveView( now, guard.problem(), waiting.size(), running.size(), budgets.allToday(), gateways, models, run, wait,
                                 List.copyOf( ended ), List.copyOf( minutes ) ) ;
        } ) ;
    }

    private ModelView modelView( CentralSetup central, String name, Map<Long, String> targets, Instant now ) {
        Model m = central.models().get( name ) ;
        Tier tier = central.tierOf( name ) ;
        long ms = now.toEpochMilli() ;
        HoldView hold = viewOf( holds.get( Holds.model( name ) ) ) ;
        if( hold == null ) hold = viewOf( holds.get( Holds.tier( m.gateway(), tier ) ) ) ;
        if( hold == null && window( Holds.model( name ), ms ).isDayUsedUp( ms, m.rpd() ) ) {
            hold = new HoldView( FailureKind.RATE_LIMITED_RPD.name(), "Daily limit reached", Instant.ofEpochMilli( RateWindow.nextDay( ms ) ) ) ;
        }
        Double average = averageMs.get( name ) ;
        return new ModelView( name, m.displayName() == null ? name : m.displayName(), m.gateway(), tier.name(), m.enabled(),
                              (int)running.values().stream().filter( a -> a.model.equals( name ) ).count(), m.maxParallel(),
                              (int)targets.values().stream().filter( name::equals ).count(), window( Holds.model( name ), ms ).today( ms ), m.rpd(),
                              average == null ? null : Math.round( average ), holds.get( Holds.passthrough( name ) ) != null, hold ) ;
    }

    /** The model that a waiting job hopes for. Null if there is none. */
    private String targetOf( SetupSet set, LiveJob job, Instant now ) {
        return set.routeOf( job.appId, job.root, job.images )
                  .flatMap( route -> new Router( route, progress( job, now ), m -> null ).next() ).orElse( null ) ;
    }

    private WaitView waitView( SetupSet set, LiveJob j, String target, Instant now ) {
        App app = set.getApps().get( j.appId ) ;
        FailureKind held = target == null || app == null ? null : holdOf( set, app, target, now ) ;
        return new WaitView( j.id, j.appName, j.root, j.purpose, j.due.name(), target, held == null ? null : held.name(), j.attempts, j.waitingSince ) ;
    }

    private static HoldView viewOf( Hold h ) { return h == null ? null : new HoldView( h.kind().name(), h.reason(), h.until() ) ; }
}
