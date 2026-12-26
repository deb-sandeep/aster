package com.sandy.aster.gateway.service.alert;

import com.sandy.aster.gateway.dao.alert.Alert;
import com.sandy.aster.gateway.dao.alert.Severity;
import com.sandy.aster.gateway.dao.alert.repo.AlertRepo;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Sends errors and worse at once, and warnings once a day. A mail leaves the
 * house, so it has the titles only, and a link to the rest.
 */
@Slf4j
@Component
@EnableConfigurationProperties( MailProperties.class )
public class AlertMailer {

    private static final Set<Severity> URGENT = Set.of( Severity.ERROR, Severity.CRITICAL ) ;
    private static final Set<Severity> CAN_WAIT = Set.of( Severity.WARNING ) ;

    // What is older is no news, for example when mails are turned on
    private static final Duration NEWS = Duration.ofDays( 3 ) ;
    // For a problem that comes and goes
    private static final Duration PAUSE = Duration.ofHours( 1 ) ;
    private static final Duration RETRY_AFTER = Duration.ofMinutes( 5 ) ;

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern( "d MMM, HH:mm", Locale.ENGLISH ).withZone( ZoneId.systemDefault() ) ;

    private final MailProperties props ;
    private final JavaMailSender sender ;
    private final AlertRepo repo ;
    private final AppRegistry registry ;
    private final TransactionTemplate tx ;

    private final ReentrantLock sending = new ReentrantLock() ;
    private volatile Instant notBefore = Instant.EPOCH ;

    public AlertMailer( MailProperties props, ObjectProvider<JavaMailSender> sender, AlertRepo repo,
                        AppRegistry registry, TransactionTemplate tx ) {
        this.props = props ;
        this.sender = sender.getIfAvailable() ;
        this.repo = repo ;
        this.registry = registry ;
        this.tx = tx ;
        if( props.to().isEmpty() ) log.info( "Alerts aren't mailed: aster.gateway.mail.to isn't set" ) ;
        else if( this.sender == null ) log.error( "Alerts can't be mailed: spring.mail.host isn't set" ) ;
    }

    // At a rate, not with a delay: those tasks share a thread, which a slow mail server would hold up
    @Scheduled( fixedRate = 15_000, initialDelay = 30_000 )
    public void sendUrgent() {
        if( !isOn() || Instant.now().isBefore( notBefore ) || !sending.tryLock() ) return ;
        try {
            Instant now = Instant.now() ;
            List<Alert> news = repo.findToMail( URGENT, now.minus( NEWS ) ).stream()
                    .filter( a -> !repo.existsByAppIdAndPlatformAndAlertKeyAndMailedAtAfter(
                            a.getAppId(), a.isPlatform(), a.getAlertKey(), now.minus( PAUSE ) ) ).toList() ;
            send( news, news.size() == 1 ? nameOf( news.getFirst() ) : news.size() + " alerts" ) ;
        }
        finally {
            sending.unlock() ;
        }
    }

    @Scheduled( cron = "${aster.gateway.mail.summary-cron:0 0 8 * * *}" )
    public void sendSummary() {
        if( !isOn() ) return ;
        sending.lock() ;
        try {
            List<Alert> news = repo.findToMail( CAN_WAIT, Instant.now().minus( NEWS ) ) ;
            send( news, "Daily summary, " + news.size() + ( news.size() == 1 ? " warning" : " warnings" ) ) ;
        }
        finally {
            sending.unlock() ;
        }
    }

    private boolean isOn() {
        return sender != null && !props.to().isEmpty() ;
    }

    private void send( List<Alert> news, String subject ) {
        if( news.isEmpty() ) return ;
        StringBuilder text = new StringBuilder() ;
        for( Alert a : news ) {
            text.append( a.getSeverity() ).append( "  " ).append( nameOf( a ) ).append( '\n' )
                .append( TIME.format( a.getRaisedAt() ) ) ;
            if( a.getOccurrences() > 1 ) text.append( ", " ).append( a.getOccurrences() ).append( " times" ) ;
            if( a.getResolvedAt() != null ) text.append( ", resolved " ).append( TIME.format( a.getResolvedAt() ) ) ;
            text.append( "\n\n" ) ;
        }
        if( props.publicUrl() != null ) text.append( props.publicUrl().replaceAll( "/+$", "" ) ).append( "/alerts\n" ) ;

        SimpleMailMessage mail = new SimpleMailMessage() ;
        mail.setTo( props.to().toArray( String[]::new ) ) ;
        mail.setFrom( props.from() != null ? props.from()
                      : sender instanceof JavaMailSenderImpl s ? s.getUsername() : null ) ;
        mail.setSubject( "[Aster] " + subject ) ;
        mail.setText( text.toString() ) ;
        try {
            sender.send( mail ) ;
        }
        catch( MailException e ) {
            // Not an alert itself, which couldn't be mailed either
            log.error( "Can't mail {} alerts. Tried again in {} minutes.", news.size(), RETRY_AFTER.toMinutes(), e ) ;
            notBefore = Instant.now().plus( RETRY_AFTER ) ;
            return ;
        }
        log.info( "Mailed {} alerts", news.size() ) ;
        Instant now = Instant.now() ;
        List<Long> ids = news.stream().map( Alert::getId ).toList() ;
        tx.executeWithoutResult( s -> repo.findAllById( ids ).forEach( a -> a.setMailedAt( now ) ) ) ;
    }

    private String nameOf( Alert a ) {
        String app = registry.find( a.getAppId() ).map( h -> h.manifest().name() ).orElse( a.getAppId() ) ;
        return app + ": " + a.getTitle() ;
    }
}
