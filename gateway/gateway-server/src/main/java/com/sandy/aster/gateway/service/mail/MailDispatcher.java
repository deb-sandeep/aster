package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.gateway.dao.mail.Mail;
import com.sandy.aster.gateway.dao.mail.MailState;
import com.sandy.aster.gateway.dao.mail.repo.MailRepo;
import com.sandy.aster.gateway.service.mail.MailSettingsService.Settings;
import com.sandy.aster.gateway.service.mail.MailTransport.RefusedException;
import jakarta.annotation.PostConstruct;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/** Sends what is queued, one after the other. */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailDispatcher {

    private static final long FIRST_WAIT = 5 ;
    private static final long MAX_WAIT = 60 ;
    private static final int MAX_ERROR = 1000 ;

    private final MailRepo repo ;
    private final MailFiles files ;
    private final MailSettingsService settings ;
    private final MailTransport transport ;
    private final TransactionTemplate tx ;

    private final ReentrantLock sending = new ReentrantLock() ;
    // If the mail server is down, the others needn't try either
    private volatile Instant notBefore = Instant.EPOCH ;

    /** Nobody knows whether those went out. Twice is better than never. */
    @PostConstruct
    void recover() {
        List<Mail> interrupted = repo.findByState( MailState.SENDING ) ;
        interrupted.forEach( m -> m.setState( MailState.QUEUED ) ) ;
        repo.saveAll( interrupted ) ;
    }

    /** For new settings: whatever went wrong before may work now. */
    public void retryNow() {
        tx.executeWithoutResult( status -> {
            Instant now = Instant.now() ;
            for( Mail m : repo.findByState( MailState.QUEUED ) ) m.setNextAttemptAt( now ) ;
        } ) ;
        notBefore = Instant.EPOCH ;
    }

    // At a rate, not with a delay: those tasks share a thread, which a slow mail server would hold up
    @Scheduled( fixedRate = 5_000, initialDelay = 20_000 )
    public void sendQueued() {
        if( !sending.tryLock() ) return ;
        try {
            while( !Instant.now().isBefore( notBefore ) ) {
                Settings s = settings.getReady().orElse( null ) ;
                Mail mail = s == null ? null : takeNext().orElse( null ) ;
                if( mail == null ) return ;
                send( s, mail ) ;
            }
        }
        finally {
            sending.unlock() ;
        }
    }

    private Optional<Mail> takeNext() {
        return tx.execute( status -> {
            Optional<Mail> next = repo.findFirstByStateAndNextAttemptAtLessThanEqualOrderById( MailState.QUEUED, Instant.now() ) ;
            next.ifPresent( m -> {
                m.setState( MailState.SENDING ) ;
                m.setAttempts( m.getAttempts() + 1 ) ;
            } ) ;
            return next ;
        } ) ;
    }

    private void send( Settings s, Mail mail ) {
        try {
            MimeMessage message = files.read( mail ) ;
            transport.send( s, message ) ;
            Instant now = Instant.now() ;
            change( mail, m -> {
                m.setState( MailState.SENT ) ;
                m.setSentAt( now ) ;
                m.setNextAttemptAt( null ) ;
                m.setLastError( null ) ;
                m.setRecipient( s.recipient() ) ;
            } ) ;
            // As it went out, with sender, recipient and date
            files.write( mail, message ) ;
            log.info( "Sent mail {} of {}", mail.getId(), mail.getSender() ) ;
        }
        catch( RefusedException e ) {
            log.warn( "Mail {} of {} wasn't sent: {}", mail.getId(), mail.getSender(), e.getMessage() ) ;
            if( e.isFinal() || isTooOld( mail ) ) fail( mail, e.getMessage() ) ;
            else tryLater( mail, e.getMessage() ) ;
        }
        catch( IOException | MessagingException e ) {
            log.error( "Can't read mail {}", mail.getId(), e ) ;
            fail( mail, "Its content can't be read" ) ;
        }
        catch( RuntimeException e ) {
            // Such as the database. If this fails too, the next start puts it back into the queue
            log.error( "Mail {} was interrupted", mail.getId(), e ) ;
            tryLater( mail, "Something went wrong in Aster. The log of the gateway says more." ) ;
        }
    }

    private boolean isTooOld( Mail mail ) {
        return mail.getCreatedAt().plus( MailService.GIVE_UP_AFTER ).isBefore( Instant.now() ) ;
    }

    private void fail( Mail mail, String error ) {
        change( mail, m -> {
            m.setState( MailState.FAILED ) ;
            m.setNextAttemptAt( null ) ;
            m.setLastError( shorten( error ) ) ;
        } ) ;
    }

    private void tryLater( Mail mail, String error ) {
        long minutes = Math.min( MAX_WAIT, FIRST_WAIT << Math.min( mail.getAttempts() - 1, 10 ) ) ;
        Instant next = Instant.now().plus( Duration.ofMinutes( minutes ) ) ;
        notBefore = next ;
        change( mail, m -> {
            m.setState( MailState.QUEUED ) ;
            m.setNextAttemptAt( next ) ;
            m.setLastError( shorten( error ) ) ;
        } ) ;
    }

    private void change( Mail mail, Consumer<Mail> change ) {
        tx.executeWithoutResult( status -> repo.findById( mail.getId() ).ifPresent( change ) ) ;
    }

    private String shorten( String s ) {
        return s.length() <= MAX_ERROR ? s : s.substring( 0, MAX_ERROR ) ;
    }

    /** Sends at once, and says what the mail server answered. It isn't kept. */
    public void sendTest( Settings unchecked ) {
        Settings s = settings.complete( unchecked ) ;
        MailDraft draft = new MailDraft( null, "Test mail from Aster", null,
                "<h2>It works</h2><p>Aster can send mails with these settings.</p>", List.of(), List.of(), "/" ) ;
        try {
            transport.send( s, MailMessages.make( draft, s.publicUrl() ) ) ;
        }
        catch( RefusedException e ) {
            throw new ConflictException( e.getMessage() ) ;
        }
        catch( MessagingException e ) {
            throw new IllegalStateException( e ) ;
        }
    }
}
