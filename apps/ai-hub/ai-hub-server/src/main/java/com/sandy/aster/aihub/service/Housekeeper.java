package com.sandy.aster.aihub.service;

import com.sandy.aster.aihub.dao.UsageDao;
import com.sandy.aster.aihub.service.audit.AuditGuard;
import com.sandy.aster.aihub.service.audit.StorageService;
import com.sandy.aster.aihub.service.audit.StorageService.Forecast;
import com.sandy.aster.aihub.service.provider.ModelClient;
import com.sandy.aster.aihub.service.schedule.LiveView;
import com.sandy.aster.aihub.service.schedule.LiveView.GatewayView;
import com.sandy.aster.aihub.service.schedule.LiveView.HoldView;
import com.sandy.aster.aihub.service.schedule.LiveView.ModelView;
import com.sandy.aster.aihub.service.schedule.LiveView.WaitView;
import com.sandy.aster.aihub.service.schedule.Scheduler;
import com.sandy.aster.aihub.service.setup.SetupService;
import com.sandy.aster.aihub.service.setup.SetupSet;
import com.sandy.aster.aihub.service.setup.SetupSet.App;
import com.sandy.aster.aihub.service.setup.Tier;
import com.sandy.aster.aihub.service.usage.UsageService;
import com.sandy.aster.aihub.service.usage.UsageService.Budget;
import com.sandy.aster.core.alert.Alert;
import com.sandy.aster.core.alert.Alerts;
import com.sandy.aster.core.alert.Severity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Looks after the audit and gateways that are away, and reports what needs attention. */
@Slf4j
@Component
@RequiredArgsConstructor
public class Housekeeper implements SmartLifecycle {

    private static final String HOLD_UNREACHABLE = "UNREACHABLE" ;
    private static final String HOLD_OPERATOR = "OTHER" ;
    private static final String HOLD_DAY = "RATE_LIMITED_RPD" ;
    private static final int MANY_REQUESTS = 10 ;

    private final AuditGuard guard ;
    private final StorageService storage ;
    private final Scheduler scheduler ;
    private final SetupService setup ;
    private final UsageService usage ;
    private final UsageDao usageDao ;
    private final ModelClient client ;
    private final HubSettings settings ;
    private final Alerts alerts ;
    private final Clock clock ;

    private ScheduledExecutorService timer ;
    private final Map<String, Alert> raised = new HashMap<>() ;

    @Override
    public void start() {
        timer = Executors.newSingleThreadScheduledExecutor( Thread.ofPlatform().name( "housekeeper" ).daemon().factory() ) ;
        timer.scheduleWithFixedDelay( safely( guard::check ), 10, 10, TimeUnit.SECONDS ) ;
        timer.scheduleWithFixedDelay( safely( this::lookAfterGateways ), 30, 60, TimeUnit.SECONDS ) ;
        timer.scheduleWithFixedDelay( safely( this::report ), 20, 60, TimeUnit.SECONDS ) ;
    }

    @Override public void stop() { timer.shutdownNow() ; timer = null ; }

    @Override public boolean isRunning() { return timer != null ; }

    /** Otherwise a gateway without traffic would stay reported as away. */
    void lookAfterGateways() {
        SetupSet set = setup.current() ;
        for( GatewayView g : scheduler.view().gateways() ) {
            if( g.hold() == null || !g.hold().kind().equals( HOLD_UNREACHABLE ) ) continue ;
            try {
                client.models( set.getCentral().gateways().get( g.name() ), set.keyOf( g.name() ) ) ;
                scheduler.isBack( g.name() ) ;
            }
            catch( IOException e ) {
                log.debug( "{} is still away", g.name() ) ;
            }
            catch( InterruptedException e ) {
                Thread.currentThread().interrupt() ;
                return ;
            }
        }
    }

    /** Finds out everything that is wrong now. What was wrong before and isn't any more has ended. */
    void report() throws IOException {
        Map<String, Alert> now = new HashMap<>() ;
        if( guard.problem() != null ) {
            add( now, Alert.of( Severity.CRITICAL, "audit-stopped", "The AI hub sends nothing, because its audit can't be stored" )
                           .withDetail( guard.problem() ).withLink( "hub/storage" ) ) ;
        }
        else space( now ) ;
        LiveView view = scheduler.view() ;
        for( GatewayView g : view.gateways() ) gateway( now, g ) ;
        for( ModelView m : view.models() ) model( now, m ) ;
        for( WaitView w : view.waiting() ) {
            if( w.due().equals( "NOW" ) && w.since().plus( Duration.ofMinutes( settings.getWarnAtWaitingMinutes() ) ).isBefore( clock.instant() ) ) {
                add( now, Alert.of( Severity.WARNING, "waiting-too-long", "Jobs for 'now' have been waiting for more than "
                                    + settings.getWarnAtWaitingMinutes() + " minutes" ).withLink( "hub/live" ) ) ;
            }
        }
        for( App app : setup.current().getApps().values() ) budget( now, app ) ;
        for( UsageDao.Failures f : usageDao.failuresSince( clock.instant().minus( Duration.ofHours( 1 ) ) ) ) {
            if( f.requests() < MANY_REQUESTS || f.failures() * 2 < f.requests() ) continue ;
            add( now, Alert.of( Severity.WARNING, "failures/" + key( f.model() ), "Most requests to " + f.model() + " fail" )
                           .withDetail( f.failures() + " of " + f.requests() + " in the last hour" ).withLink( "hub/live" ) ) ;
        }
        raised.keySet().stream().filter( k -> !now.containsKey( k ) ).toList().forEach( k -> {
            alerts.resolve( k ) ;
            raised.remove( k ) ;
        } ) ;
        now.forEach( ( k, a ) -> {
            Alert before = raised.put( k, a ) ;
            if( before == null || before.severity() != a.severity() ) alerts.raise( a ) ;
        } ) ;
    }

    private void space( Map<String, Alert> now ) throws IOException {
        Forecast f = storage.forecast() ;
        long gb = f.freeBytes() / AuditGuard.GB ;
        boolean soon = f.daysLeft() != null && f.daysLeft() < settings.getErrorAtDays() ;
        boolean later = f.daysLeft() != null && f.daysLeft() < settings.getWarnAtDays() ;
        if( !soon && !later && gb >= settings.getWarnAtFreeGb() ) return ;
        add( now, Alert.of( soon ? Severity.ERROR : Severity.WARNING, "audit-space", "Space for the audit of the AI hub runs out" )
                       .withDetail( gb + " GB are free" + ( f.daysLeft() == null ? "" : ", which last for about " + f.daysLeft() + " days" )
                                    + ". Then nothing is sent any more" ).withLink( "hub/storage" ) ) ;
    }

    private static void gateway( Map<String, Alert> now, GatewayView g ) {
        if( !g.enabled() || g.hold() == null ) return ;
        if( g.hold().kind().equals( HOLD_UNREACHABLE ) || g.hold().kind().equals( HOLD_OPERATOR ) ) {
            add( now, Alert.of( Severity.ERROR, "gateway/" + key( g.name() ), g.name() + " can't be used" ).withDetail( g.hold().reason() ).withLink( "hub/models" ) ) ;
        }
    }

    private static void model( Map<String, Alert> now, ModelView m ) {
        HoldView h = m.hold() ;
        if( !m.enabled() || h == null ) return ;
        if( h.kind().equals( HOLD_OPERATOR ) ) {
            add( now, Alert.of( Severity.ERROR, "model/" + key( m.name() ), m.name() + " can't be used" ).withDetail( h.reason() ).withLink( "hub/models" ) ) ;
        }
        if( h.kind().equals( HOLD_DAY ) ) {
            add( now, Alert.of( Severity.INFO, "daily-limit/" + key( m.name() ), "The daily limit of " + m.name() + " is reached" ).withDetail( h.reason() ).withLink( "hub/live" ) ) ;
        }
    }

    private void budget( Map<String, Alert> now, App app ) {
        if( !app.enabled() || !app.bounds().tiers().contains( Tier.PAID ) ) return ;
        Budget b = usage.budget( app ) ;
        int used = Math.max( percent( b.spentToday(), b.dailyBudget() ), percent( b.spentThisMonth(), b.monthlyBudget() ) ) ;
        if( used < 80 ) return ;
        add( now, Alert.of( used >= 100 ? Severity.ERROR : Severity.WARNING, "budget/" + key( app.name() ),
                            used >= 100 ? "The AI budget of " + app.name() + " is spent" : "The AI budget of " + app.name() + " is nearly spent" )
                       .withDetail( "$" + b.spentToday().stripTrailingZeros().toPlainString() + " today, $"
                                    + b.spentThisMonth().stripTrailingZeros().toPlainString() + " this month" ).withLink( "hub/usage" ) ) ;
    }

    /** A budget of 0 is a choice, and nothing to report. */
    private static int percent( BigDecimal spent, BigDecimal budget ) {
        return budget.signum() == 0 ? 0 : spent.multiply( BigDecimal.valueOf( 100 ) ).divide( budget, 0, java.math.RoundingMode.DOWN ).intValue() ;
    }

    private static void add( Map<String, Alert> now, Alert a ) { now.put( a.key(), a ) ; }

    private static String key( String name ) {
        String clean = name.replaceAll( "[^A-Za-z0-9._-]", "_" ) ;
        return clean.length() > 80 ? clean.substring( 0, 80 ) : clean ;
    }

    private interface Task { void run() throws Exception ; }

    private static Runnable safely( Task task ) {
        return () -> {
            try { task.run() ; }
            // A task that throws would never run again
            catch( Exception e ) { log.error( "Housekeeping failed", e ) ; }
        } ;
    }
}
