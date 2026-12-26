package com.sandy.aster.gateway.service.alert;

import com.sandy.aster.gateway.dao.alert.Alert;
import com.sandy.aster.gateway.dao.alert.Severity;
import com.sandy.aster.gateway.dao.alert.repo.AlertRepo;
import com.sandy.aster.gateway.dao.mail.SenderKind;
import com.sandy.aster.gateway.service.mail.MailDraft;
import com.sandy.aster.gateway.service.mail.MailService;
import com.sandy.aster.gateway.service.mail.MailSettingsService;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.session.UserRoles;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
 * Mails errors and worse at once, and warnings once a day. A mail leaves the
 * house, so it has the titles only, and a link to the rest.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertMailer {

    private static final Set<Severity> URGENT = Set.of( Severity.ERROR, Severity.CRITICAL ) ;
    private static final Set<Severity> CAN_WAIT = Set.of( Severity.WARNING ) ;

    // What is older is no news, for example when mails are turned on
    private static final Duration NEWS = Duration.ofDays( 3 ) ;
    // For a problem that comes and goes
    private static final Duration PAUSE = Duration.ofHours( 1 ) ;

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern( "d MMM, HH:mm", Locale.ENGLISH ).withZone( ZoneId.systemDefault() ) ;

    private final AlertRepo repo ;
    private final AppRegistry registry ;
    private final MailService mails ;
    private final MailSettingsService settings ;
    private final TransactionTemplate tx ;

    private final ReentrantLock sending = new ReentrantLock() ;

    @Scheduled( fixedRate = 15_000, initialDelay = 30_000 )
    public void sendUrgent() {
        if( !isOn() || !sending.tryLock() ) return ;
        try {
            Instant now = Instant.now() ;
            List<Alert> news = findNews( URGENT ).stream()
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
            List<Alert> news = findNews( CAN_WAIT ) ;
            send( news, "Daily summary, " + news.size() + ( news.size() == 1 ? " warning" : " warnings" ) ) ;
        }
        finally {
            sending.unlock() ;
        }
    }

    private boolean isOn() {
        return settings.getReady().filter( s -> s.alertsEnabled() ).isPresent() ;
    }

    // That mails can't be sent is of no use in a mail
    private List<Alert> findNews( Set<Severity> severities ) {
        return repo.findToMail( severities, Instant.now().minus( NEWS ) ).stream()
                .filter( a -> !( a.isPlatform() && a.getAppId().equals( UserRoles.GATEWAY ) &&
                                 a.getAlertKey().equals( AlertWatcher.MAIL ) ) ).toList() ;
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
        String title = "[Aster] " + subject ;
        if( title.length() > MailDraft.MAX_SUBJECT ) title = title.substring( 0, MailDraft.MAX_SUBJECT - 1 ) + "…" ;
        MailDraft draft = new MailDraft( null, title, text.toString().strip(), null, List.of(), List.of(), "/alerts" ) ;
        List<Long> ids = news.stream().map( Alert::getId ).toList() ;
        // Together: neither twice nor never
        tx.executeWithoutResult( status -> {
            mails.queue( SenderKind.GATEWAY, UserRoles.GATEWAY, draft ) ;
            Instant now = Instant.now() ;
            repo.findAllById( ids ).forEach( a -> a.setMailedAt( now ) ) ;
        } ) ;
    }

    private String nameOf( Alert a ) {
        String app = registry.find( a.getAppId() ).map( h -> h.manifest().name() ).orElse( a.getAppId() ) ;
        return app + ": " + a.getTitle() ;
    }
}
