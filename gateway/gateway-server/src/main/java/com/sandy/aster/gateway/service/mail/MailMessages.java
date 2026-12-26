package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.gateway.service.mail.MailDraft.MailFile;
import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeUtility;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.mail.javamail.MimeMessageHelper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Makes complete mails, and takes them apart again. */
final class MailMessages {

    /** @param contentId Null if it isn't an image inside the HTML */
    record Attached( String name, String contentType, String contentId, byte[] content ) {}

    /** Text and HTML can be null. */
    record Content( String text, String html, List<Attached> images, List<Attached> attachments ) {}

    private MailMessages() {}

    /** @param url Added as a link. Can be null */
    static MimeMessage make( MailDraft draft, String url ) throws MessagingException {
        MimeMessage message = new MimeMessage( (Session)null ) ;
        MimeMessageHelper helper = new MimeMessageHelper( message, true, StandardCharsets.UTF_8.name() ) ;
        helper.setSubject( draft.subject() ) ;
        String text = draft.text() != null ? draft.text() : MailText.fromHtml( draft.html() ) ;
        String html = draft.html() ;
        if( url != null ) {
            text = MailText.addLink( text, url ) ;
            if( html != null ) html = MailText.addLinkToHtml( html, url ) ;
        }
        if( html == null ) helper.setText( text ) ;
        else helper.setText( text, html ) ;
        for( MailFile f : draft.images() ) {
            helper.addInline( f.name(), f.name(), new ByteArrayResource( f.content() ), typeOf( f.name() ) ) ;
        }
        for( MailFile f : draft.attachments() ) {
            helper.addAttachment( f.name(), new ByteArrayResource( f.content() ), typeOf( f.name() ) ) ;
        }
        message.saveChanges() ;
        return message ;
    }

    static MimeMessage read( InputStream in ) throws MessagingException {
        return new MimeMessage( null, in ) ;
    }

    static Content contentOf( MimeMessage message ) throws MessagingException, IOException {
        Collector c = new Collector() ;
        c.collect( message ) ;
        return new Content( c.text, c.html, c.images, c.attachments ) ;
    }

    // From the name, since what a sender claims could be anything
    private static String typeOf( String name ) {
        return MediaTypeFactory.getMediaType( name ).orElse( MediaType.APPLICATION_OCTET_STREAM ).toString() ;
    }

    private static final class Collector {

        private String text ;
        private String html ;
        private final List<Attached> images = new ArrayList<>() ;
        private final List<Attached> attachments = new ArrayList<>() ;

        void collect( Part part ) throws MessagingException, IOException {
            if( part.isMimeType( "multipart/*" ) ) {
                Multipart parts = (Multipart)part.getContent() ;
                for( int i = 0; i < parts.getCount(); i++ ) collect( parts.getBodyPart( i ) ) ;
                return ;
            }
            String name = part.getFileName() == null ? null : MimeUtility.decodeText( part.getFileName() ) ;
            String[] ids = part instanceof BodyPart ? part.getHeader( "Content-ID" ) : null ;
            if( ids != null ) images.add( attached( part, name, ids[ 0 ].replaceAll( "^<|>$", "" ) ) ) ;
            else if( name != null ) attachments.add( attached( part, name, null ) ) ;
            else if( part.isMimeType( "text/html" ) ) html = (String)part.getContent() ;
            else if( part.isMimeType( "text/plain" ) ) text = (String)part.getContent() ;
        }

        private Attached attached( Part part, String name, String contentId ) throws MessagingException, IOException {
            try( InputStream in = part.getInputStream() ) {
                String shown = contentId != null ? contentId : name ;
                return new Attached( shown, typeOf( shown ), contentId, in.readAllBytes() ) ;
            }
        }
    }
}
