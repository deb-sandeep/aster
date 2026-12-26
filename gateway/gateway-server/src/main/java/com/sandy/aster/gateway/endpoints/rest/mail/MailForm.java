package com.sandy.aster.gateway.endpoints.rest.mail;

import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.gateway.service.mail.MailDraft;
import com.sandy.aster.gateway.service.mail.MailDraft.MailFile;
import com.sandy.aster.gateway.service.mail.MailTooLargeException;
import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.ContentDisposition;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;
import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the form with a mail. Spring could do it too, but only with a setting
 * for the whole gateway, which would touch uploads on their way to applications.
 */
final class MailForm {

    // Boundaries and headers come on top of the mail
    private static final int MAX_BYTES = (int)MailDraft.MAX_BYTES + 256 * 1024 ;

    private final Map<String, String> fields = new HashMap<>() ;
    private final Map<String, List<MailFile>> files = new HashMap<>() ;

    static MailForm read( HttpServletRequest request ) throws IOException {
        if( request.getContentLengthLong() > MAX_BYTES ) throw new MailTooLargeException() ;
        byte[] body = request.getInputStream().readNBytes( MAX_BYTES + 1 ) ;
        if( body.length > MAX_BYTES ) throw new MailTooLargeException() ;
        MailForm form = new MailForm() ;
        try {
            MimeMultipart parts = new MimeMultipart( new ByteArrayDataSource( body, request.getContentType() ) ) ;
            for( int i = 0; i < parts.getCount(); i++ ) form.add( parts.getBodyPart( i ) ) ;
        }
        catch( MessagingException e ) {
            throw new InvalidRequestException( "The form can't be read" ) ;
        }
        return form ;
    }

    private void add( BodyPart part ) throws MessagingException, IOException {
        String[] header = part.getHeader( "Content-Disposition" ) ;
        if( header == null ) return ;
        ContentDisposition disposition = new ContentDisposition( utf8( header[ 0 ] ) ) ;
        String name = disposition.getParameter( "name" ) ;
        if( name == null ) return ;
        String fileName = disposition.getParameter( "filename" ) ;
        byte[] content = part.getInputStream().readAllBytes() ;
        if( fileName == null ) fields.put( name, new String( content, StandardCharsets.UTF_8 ) ) ;
        else files.computeIfAbsent( name, n -> new ArrayList<>() ).add( new MailFile( fileName, content ) ) ;
    }

    // Mails have other rules for headers than forms, which are in UTF-8
    private static String utf8( String header ) {
        return new String( header.getBytes( StandardCharsets.ISO_8859_1 ), StandardCharsets.UTF_8 ) ;
    }

    /** Null if there is no such field. */
    String field( String name ) {
        return fields.get( name ) ;
    }

    List<MailFile> files( String name ) {
        return files.getOrDefault( name, List.of() ) ;
    }
}
