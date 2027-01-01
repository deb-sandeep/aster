package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.db.ListConditions;
import com.sandy.aster.gateway.dao.mail.Mail;
import com.sandy.aster.gateway.dao.mail.MailState;
import com.sandy.aster.gateway.dao.mail.SenderKind;
import com.sandy.aster.gateway.dao.mail.repo.MailRepo;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.mail.MailMessages.Attached;
import com.sandy.aster.gateway.service.mail.MailMessages.Content;
import com.sandy.aster.gateway.service.mail.MailSettingsService.Settings;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.persistence.criteria.Expression;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Keeps every mail, from before it is sent until it is deleted. */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailService {

    static final int MAX_PER_HOUR = 30 ;
    static final Duration GIVE_UP_AFTER = Duration.ofDays( 3 ) ;

    private static final Duration LATE_AFTER = Duration.ofHours( 1 ) ;
    private static final Duration FAILURE_MATTERS = Duration.ofDays( 1 ) ;
    private static final int MAX_PAGE = 200 ;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern( "yyyy-MM-dd" ).withZone( ZoneId.systemDefault() ) ;

    /** All parts are optional. Text is a part of the subject. */
    /** All parts are optional. The time of a mail is when it was sent or, until then, when it was queued. */
    public record MailFilter( List<String> sender, List<MailState> state, String text, Instant from, Instant to,
                              Long minBytes, Long maxBytes ) {}

    /** What the list can be sorted by. */
    public enum MailSort { TIME, SENDER, SUBJECT, SIZE, STATE }

    public record AttachmentInfo( int number, String name, String contentType, long sizeBytes ) {}

    /**
     * @param text Null if the file of the mail is gone
     * @param hasHtml Whether there is more to see than the text
     */
    public record MailDetail( Mail mail, String text, boolean hasHtml, List<AttachmentInfo> attachments ) {}

    public record Download( String name, String contentType, byte[] content ) {}

    private final MailRepo repo ;
    private final MailFiles files ;
    private final MailSettingsService settings ;
    private final AuditService audit ;
    private final TransactionTemplate tx ;

    // ---------------- Queueing -----------------------------------------------

    /**
     * Saves a mail, to be sent as soon as possible. Joins the transaction of
     * the caller, if there is one.
     *
     * @return The one that is already there, if this sender has used the ID before
     */
    public Mail queue( SenderKind kind, String sender, MailDraft draft ) {
        Settings s = settings.get() ;
        if( !s.isComplete() ) throw new MailNotReadyException() ;
        if( draft.size() > MailDraft.MAX_BYTES ) throw new MailTooLargeException() ;
        Optional<Mail> known = findKnown( kind, sender, draft ) ;
        if( known.isPresent() ) return known.get() ;
        if( kind != SenderKind.GATEWAY && !hasRoom( kind, sender ) ) throw new TooManyMailsException( MAX_PER_HOUR ) ;

        String url = draft.path() == null || s.publicUrl() == null ? null
                   : s.publicUrl().replaceAll( "/+$", "" ) + draft.path() ;
        Mail mail = new Mail() ;
        mail.setSenderKind( kind ) ;
        mail.setSender( sender ) ;
        mail.setSenderMailId( draft.senderMailId() ) ;
        mail.setSubject( draft.subject() ) ;
        mail.setAttachments( draft.attachments().size() ) ;
        try {
            return save( mail, MailMessages.make( draft, url ) ) ;
        }
        catch( MessagingException e ) {
            throw new IllegalStateException( "Can't make a mail for " + sender, e ) ;
        }
        catch( DataIntegrityViolationException e ) {
            // The same one, twice at the same time
            return findKnown( kind, sender, draft ).orElseThrow( () -> e ) ;
        }
    }

    boolean hasRoom( SenderKind kind, String sender ) {
        return repo.countBySenderKindAndSenderAndResendOfIsNullAndCreatedAtAfter(
                kind, sender, Instant.now().minus( Duration.ofHours( 1 ) ) ) < MAX_PER_HOUR ;
    }

    private Optional<Mail> findKnown( SenderKind kind, String sender, MailDraft draft ) {
        return draft.senderMailId() == null ? Optional.empty()
             : repo.findBySenderKindAndSenderAndSenderMailId( kind, sender, draft.senderMailId() ) ;
    }

    // The row first, since the file is named after its ID
    private Mail save( Mail mail, MimeMessage message ) {
        return tx.execute( status -> {
            Instant now = Instant.now() ;
            mail.setFolder( files.folderOfToday() ) ;
            mail.setState( MailState.QUEUED ) ;
            mail.setCreatedAt( now ) ;
            mail.setNextAttemptAt( now ) ;
            Mail saved = repo.saveAndFlush( mail ) ;
            saved.setSizeBytes( files.write( saved, message ) ) ;
            return repo.save( saved ) ;
        } ) ;
    }

    // ---------------- Showing ------------------------------------------------

    /** The latest first. */
    /** @param sort The newest first if it is null */
    public Page<Mail> search( MailFilter f, MailSort sort, boolean descending, int page, int size ) {
        Specification<Mail> matching = ( mail, query, cb ) -> {
            Expression<Instant> time = cb.coalesce( mail.get( "sentAt" ), mail.get( "createdAt" ) ) ;
            ListConditions conditions = new ListConditions( cb )
                    .oneOf( mail.get( "sender" ), f.sender() )
                    .oneOf( mail.get( "state" ), f.state() )
                    .contains( mail.get( "subject" ), f.text() )
                    .atLeast( time, f.from() )
                    .before( time, f.to() )
                    .atLeast( mail.<Long>get( "sizeBytes" ), f.minBytes() )
                    .atMost( mail.<Long>get( "sizeBytes" ), f.maxBytes() ) ;
            conditions.sort( query, sort == null ? null : switch( sort ) {
                case TIME    -> time ;
                case SENDER  -> mail.get( "sender" ) ;
                case SUBJECT -> mail.get( "subject" ) ;
                case SIZE    -> mail.get( "sizeBytes" ) ;
                case STATE   -> mail.get( "state" ) ;
            }, descending, mail.get( "id" ) ) ;
            return conditions.toPredicate() ;
        } ;
        return repo.findAll( matching, PageRequest.of( Math.max( page, 0 ), Math.clamp( size, 1, MAX_PAGE ) ) ) ;
    }

    /** Those that occur. */
    public List<String> getSenders() {
        return repo.findSenders() ;
    }

    public MailDetail get( long id ) {
        Mail mail = find( id ) ;
        if( !files.exists( mail ) ) return new MailDetail( mail, null, false, List.of() ) ;
        Content content = contentOf( mail ) ;
        List<AttachmentInfo> attachments = new ArrayList<>() ;
        for( Attached a : content.attachments() ) {
            attachments.add( new AttachmentInfo( attachments.size(), a.name(), a.contentType(), a.content().length ) ) ;
        }
        return new MailDetail( mail, content.text(), content.html() != null, attachments ) ;
    }

    /**
     * The mail as a page of its own, with its images inside. It can contain
     * anything, so a browser must show it without scripts.
     */
    public String getHtml( long id ) {
        Content content = contentOf( find( id ) ) ;
        if( content.html() == null ) return "<pre>" + HtmlUtils.htmlEscape( content.text() ) + "</pre>" ;
        String html = content.html() ;
        for( Attached image : content.images() ) {
            if( !image.contentType().startsWith( "image/" ) ) continue ;
            html = html.replace( "cid:" + image.contentId(), "data:" + image.contentType() + ";base64," +
                                 Base64.getEncoder().encodeToString( image.content() ) ) ;
        }
        return html ;
    }

    public Download getAttachment( long id, int number ) {
        List<Attached> all = contentOf( find( id ) ).attachments() ;
        if( number < 0 || number >= all.size() ) throw new NotFoundException( "There is no such attachment" ) ;
        return new Download( all.get( number ).name(), all.get( number ).contentType(), all.get( number ).content() ) ;
    }

    private Mail find( long id ) {
        return repo.findById( id ).orElseThrow( () -> new NotFoundException( "There is no such mail" ) ) ;
    }

    private List<Mail> find( List<Long> ids ) {
        List<Mail> mails = repo.findAllById( ids ) ;
        if( mails.isEmpty() || mails.size() < ids.stream().distinct().count() ) {
            throw new NotFoundException( ids.size() == 1 ? "There is no such mail" : "Some of these mails no longer exist" ) ;
        }
        return mails ;
    }

    private Content contentOf( Mail mail ) {
        try {
            return MailMessages.contentOf( open( mail ) ) ;
        }
        catch( MessagingException | IOException e ) {
            throw new IllegalStateException( "Can't read mail " + mail.getId(), e ) ;
        }
    }

    private MimeMessage open( Mail mail ) throws MessagingException, IOException {
        if( !files.exists( mail ) ) throw new NotFoundException( "The content of this mail is gone" ) ;
        return files.read( mail ) ;
    }

    // ---------------- What an admin does -------------------------------------

    /** Where one mail is, and the name to give it. */
    public record MailFileInfo( Path file, String name ) {}

    public List<MailFileInfo> getFiles( List<Long> ids ) {
        List<MailFileInfo> all = find( ids ).stream().filter( files::exists )
                .map( m -> new MailFileInfo( files.fileOf( m ), nameOf( m ) ) ).toList() ;
        if( all.isEmpty() ) throw new NotFoundException( "The content is gone" ) ;
        return all ;
    }

    public void writeZip( List<MailFileInfo> mails, OutputStream out ) throws IOException {
        try( ZipOutputStream zip = new ZipOutputStream( out ) ) {
            for( MailFileInfo m : mails ) {
                zip.putNextEntry( new ZipEntry( m.name() ) ) ;
                Files.copy( m.file(), zip ) ;
                zip.closeEntry() ;
            }
        }
    }

    // With the ID, so that two names are never the same
    private String nameOf( Mail m ) {
        String subject = m.getSubject().replaceAll( "[^\\p{L}\\p{N} ._()-]+", " " ).replaceAll( "\\s+", " " ).strip() ;
        if( subject.length() > 60 ) subject = subject.substring( 0, 60 ).strip() ;
        return ( DAY.format( m.getCreatedAt() ) + " " + m.getId() + " " + subject ).strip() + ".eml" ;
    }

    /** Queues copies. They go to the recipient of today. */
    public void resend( List<Long> ids ) {
        if( !settings.get().isComplete() ) throw new MailNotReadyException() ;
        for( Mail old : find( ids ) ) {
            Mail mail = new Mail() ;
            mail.setSenderKind( old.getSenderKind() ) ;
            mail.setSender( old.getSender() ) ;
            mail.setSubject( old.getSubject() ) ;
            mail.setAttachments( old.getAttachments() ) ;
            mail.setResendOf( old.getId() ) ;
            try {
                MimeMessage message = open( old ) ;
                for( String header : List.of( "Date", "Message-ID" ) ) message.removeHeader( header ) ;
                save( mail, message ) ;
            }
            catch( MessagingException | IOException e ) {
                throw new IllegalStateException( "Can't read mail " + old.getId(), e ) ;
            }
            audit.record( "MAIL_RESENT", "mail " + old.getId(), old.getSubject() ) ;
        }
    }

    public void delete( List<Long> ids ) {
        List<Mail> mails = tx.execute( status -> {
            List<Mail> found = find( ids ) ;
            if( found.stream().anyMatch( m -> m.getState() == MailState.SENDING ) ) {
                throw new ConflictException( "A mail is being sent at this moment. Try again." ) ;
            }
            repo.deleteAll( found ) ;
            return found ;
        } ) ;
        for( Mail m : mails ) {
            files.delete( m ) ;
            audit.record( "MAIL_DELETED", "mail " + m.getId(), m.getSubject() ) ;
        }
    }

    // ---------------- Housekeeping -------------------------------------------

    /** Null if all is well. */
    public String getTrouble() {
        if( settings.getReady().isEmpty() ) return null ;
        Instant now = Instant.now() ;
        if( repo.existsByStateAndCreatedAtBefore( MailState.QUEUED, now.minus( LATE_AFTER ) ) ) {
            return "Mails have been waiting for more than an hour. The page of a mail shows why." ;
        }
        if( repo.existsByStateAndCreatedAtAfter( MailState.FAILED, now.minus( FAILURE_MATTERS ) ) ) {
            return "A mail couldn't be sent. Its page shows why. Resend or delete it." ;
        }
        return null ;
    }

    @Scheduled( fixedDelay = 3600_000, initialDelay = 240_000 )
    public void cleanUp() {
        giveUp() ;
        int days = settings.get().keepDays() ;
        if( days > 0 ) {
            List<Mail> old = repo.findOld( Instant.now().minus( Duration.ofDays( days ) ) ) ;
            repo.deleteAllInBatch( old ) ;
            old.forEach( files::delete ) ;
            if( !old.isEmpty() ) log.info( "Deleted {} mails that are older than {} days", old.size(), days ) ;
        }
        files.deleteOthers( Instant.now().minus( Duration.ofDays( 1 ) ), repo::existsById ) ;
    }

    // Also while sending is turned off. Otherwise turning it on would send old news
    void giveUp() {
        for( Mail m : repo.findByStateAndCreatedAtBefore( MailState.QUEUED, Instant.now().minus( GIVE_UP_AFTER ) ) ) {
            m.setState( MailState.FAILED ) ;
            if( m.getLastError() == null ) m.setLastError( "Sending was turned off for too long" ) ;
            repo.save( m ) ;
        }
    }
}
