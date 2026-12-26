package com.sandy.aster.gateway.service.alert;

import com.sandy.aster.gateway.dao.alert.Severity;
import com.sandy.aster.gateway.service.alert.AlertService.Report;
import com.sandy.aster.gateway.service.alert.AlertService.Source;
import com.sandy.aster.gateway.service.control.AppState;
import com.sandy.aster.gateway.service.control.AppSupervisor;
import com.sandy.aster.gateway.service.mail.MailService;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.registry.HostedApp;
import com.sandy.aster.gateway.service.session.UserRoles;
import com.sandy.aster.gateway.service.status.HealthChecker;
import com.sandy.aster.gateway.service.status.HealthChecker.Check;
import com.sandy.aster.gateway.service.status.JobStatusReader;
import com.sandy.aster.gateway.service.status.JobStatusReader.JobStatus;
import com.sandy.aster.gateway.service.status.Problem;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;

/**
 * Raises alerts for what an application can't report itself, or needn't: that
 * it is down, that a job failed or is overdue, and that mails don't get out. Ends them when that is over.
 */
@Component
@RequiredArgsConstructor
public class AlertWatcher {

    // Checked every 5 seconds: 2 minutes, so that a deployment isn't a problem
    static final int DOWN_AFTER = 24 ;

    private static final String DOWN = "down" ;
    static final String MAIL = "mail" ;

    private final AppRegistry registry ;
    private final AppSupervisor supervisor ;
    private final HealthChecker health ;
    private final JobStatusReader jobs ;
    private final AlertService alerts ;
    private final MailService mails ;

    // The first time only after the registry was read, or every alert would seem over
    @Scheduled( fixedDelay = 10_000, initialDelay = 15_000 )
    public synchronized void watch() {
        Set<Source> lasting = new HashSet<>() ;
        for( HostedApp app : registry.all() ) {
            watchServer( app, lasting ) ;
            for( JobStatus job : jobs.read( app.id() ) ) watchJob( app, job, lasting ) ;
        }
        watchMails( lasting ) ;
        for( Source s : alerts.getOpenOfPlatform() ) {
            if( !lasting.contains( s ) ) alerts.resolve( s, Instant.now() ) ;
        }
    }

    private void watchMails( Set<Source> lasting ) {
        String trouble = mails.getTrouble() ;
        if( trouble == null ) return ;
        Source source = new Source( UserRoles.GATEWAY, true, MAIL ) ;
        lasting.add( source ) ;
        if( alerts.findOpen( source ).isEmpty() ) {
            alerts.raise( source, new Report( Severity.ERROR, "Mails can't be sent", trouble, "/admin/mail", null ),
                          Instant.now() ) ;
        }
    }

    private void watchServer( HostedApp app, Set<Source> lasting ) {
        if( app.manifest().server() == null ) return ;
        AppState state = supervisor.last( app.id() ).map( s -> s.state() ).orElse( null ) ;
        // Somebody wanted it
        if( state == AppState.STOPPED || state == AppState.STOPPING ) return ;

        Check check = health.last( app.id() ).orElse( null ) ;
        if( check != null && check.isOk() ) return ;

        Source source = new Source( app.id(), true, DOWN ) ;
        lasting.add( source ) ;
        if( check != null && check.failures() >= DOWN_AFTER && alerts.findOpen( source ).isEmpty() ) {
            raise( app, source, Severity.CRITICAL, "The server is down",
                   "Its server doesn't answer. Its log may say why.", Instant.now() ) ;
        }
    }

    private void watchJob( HostedApp app, JobStatus job, Set<Source> lasting ) {
        Source source = new Source( app.id(), true, "job/" + job.name() ) ;
        // The outcome isn't known yet
        if( job.overall().equals( "running" ) ) lasting.add( source ) ;
        if( job.problem() == null ) return ;
        lasting.add( source ) ;

        if( job.problem() == Problem.JOB_FAILED ) {
            // To the second: a restart of the application can change the last digit
            if( job.lastStart() == null && alerts.findOpen( source ).isPresent() ) return ;
            Instant at = job.lastStart() == null ? Instant.now() : job.lastStart().truncatedTo( ChronoUnit.SECONDS ) ;
            raise( app, source, Severity.ERROR, "Job " + job.name() + " failed", job.headline(), at ) ;
        }
        // If the server is down, that is the problem
        else if( health.last( app.id() ).map( Check::isOk ).orElse( false ) ) {
            raise( app, source, Severity.WARNING, "Job " + job.name() + " is overdue",
                   "It should have run, but didn't.", job.nextRun() ) ;
        }
    }

    private void raise( HostedApp app, Source source, Severity severity, String title, String detail, Instant at ) {
        alerts.raise( source, new Report( severity, title, detail, "/admin/apps/" + app.id(), null ), at ) ;
    }
}
