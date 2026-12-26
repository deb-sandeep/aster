package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.InvalidRequestException;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a sender wants to have sent. It can't name a recipient.
 *
 * @param senderMailId The sender's own ID for the mail. Can be null
 * @param text         Null to make it from the HTML
 * @param html         Null if there is only text
 * @param images       Named in the HTML as 'cid:name'
 * @param path         A page on this server, added below the text. Can be null
 */
public record MailDraft( String senderMailId, String subject, String text, String html,
                         List<MailFile> images, List<MailFile> attachments, String path ) {

    public static final int MAX_SUBJECT = 200 ;
    public static final long MAX_BYTES = 15 * 1024 * 1024 ;

    private static final int MAX_FILES = 50 ;
    private static final String ID = "[A-Za-z0-9][A-Za-z0-9._/-]{0,99}" ;
    // Mail programs differ in what else they understand in 'cid:'
    private static final String IMAGE_NAME = "[A-Za-z0-9][A-Za-z0-9._-]{0,119}" ;
    private static final String FILE_NAME = "[^\\p{Cntrl}/\\\\:.][^\\p{Cntrl}/\\\\:]{0,119}" ;
    private static final Pattern IMAGE_USE = Pattern.compile( "[\"'(]\\s*cid:([^\"')\\s]+)", Pattern.CASE_INSENSITIVE ) ;

    public record MailFile( String name, byte[] content ) {}

    public MailDraft {
        senderMailId = isEmpty( senderMailId ) ? null : senderMailId ;
        text = isEmpty( text ) ? null : text ;
        html = isEmpty( html ) ? null : html ;
        // One line, or it could add headers of its own
        subject = subject == null ? "" : subject.replaceAll( "[\\s\\p{Cntrl}]+", " " ).strip() ;
        images = List.copyOf( images ) ;
        attachments = List.copyOf( attachments ) ;

        check( senderMailId == null || senderMailId.matches( ID ), "The ID isn't valid" ) ;
        check( !subject.isEmpty(), "There is no subject" ) ;
        check( subject.length() <= MAX_SUBJECT, "The subject is longer than " + MAX_SUBJECT + " characters" ) ;
        check( text != null || html != null, "There is neither text nor HTML" ) ;
        check( images.size() + attachments.size() <= MAX_FILES, "There are more than " + MAX_FILES + " files" ) ;
        for( MailFile f : images ) check( matches( f, IMAGE_NAME ), "An image has a name that can't be used in 'cid:'" ) ;
        for( MailFile f : attachments ) check( matches( f, FILE_NAME ), "An attachment has a name that isn't valid" ) ;
        if( html != null ) checkImages( html, images ) ;
    }

    long size() {
        long size = ( text == null ? 0 : text.length() ) + ( html == null ? 0 : html.length() ) ;
        for( MailFile f : images ) size += f.content().length ;
        for( MailFile f : attachments ) size += f.content().length ;
        return size ;
    }

    private static void checkImages( String html, List<MailFile> images ) {
        Matcher m = IMAGE_USE.matcher( html ) ;
        while( m.find() ) {
            String name = m.group( 1 ) ;
            check( images.stream().anyMatch( i -> i.name().equals( name ) ), "The HTML shows an image that is missing" ) ;
        }
    }

    private static boolean matches( MailFile f, String pattern ) {
        return f.name() != null && f.name().matches( pattern ) ;
    }

    private static boolean isEmpty( String s ) {
        return s == null || s.isBlank() ;
    }

    private static void check( boolean ok, String message ) {
        if( !ok ) throw new InvalidRequestException( message ) ;
    }
}
