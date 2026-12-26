package com.sandy.aster.core.mail;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A mail to the owner of Aster. It leaves the house, so think about what is in it.
 *
 * @param id          Names the mail within the application, such as 'report/2027-01'
 * @param text        Null if there is only HTML. The gateway then makes the text from it
 * @param html        Null if there is only text
 * @param images      Shown inside the HTML, which names them as 'cid:chart.png'
 * @param link        A page of the application, as 'spa/path', added below the text. Can be null
 */
public record Mail( String id, String subject, String text, String html,
                    List<File> images, List<File> attachments, String link ) {

    private static final String ID = "[A-Za-z0-9][A-Za-z0-9._/-]{0,99}" ;
    private static final String LINK = "[A-Za-z0-9][A-Za-z0-9._~/?=&%+-]{0,400}" ;
    // Without separators, so that it stays in the folder of its mail
    private static final String FILE_NAME = "[^\\p{Cntrl}/\\\\:.][^\\p{Cntrl}/\\\\:]{0,119}" ;

    // Mail programs differ in what else they understand in 'cid:'
    private static final String IMAGE_NAME = "[A-Za-z0-9][A-Za-z0-9._-]{0,119}" ;

    public record File( String name, byte[] content ) {
        public File {
            if( name == null || !name.matches( FILE_NAME ) ) {
                throw new IllegalArgumentException( "'" + name + "' can't be the name of a file in a mail" ) ;
            }
            Objects.requireNonNull( content ) ;
        }
    }

    public Mail {
        if( id == null || !id.matches( ID ) ) throw new IllegalArgumentException( "'" + id + "' can't be the ID of a mail" ) ;
        if( subject == null || subject.isBlank() ) throw new IllegalArgumentException( "A mail needs a subject" ) ;
        if( link != null && ( !link.matches( LINK ) || link.contains( ".." ) || link.contains( "//" ) ) ) {
            throw new IllegalArgumentException( "The link of a mail must be like 'spa/path', not '" + link + "'" ) ;
        }
        images = List.copyOf( images ) ;
        for( File f : images ) {
            if( !f.name().matches( IMAGE_NAME ) ) throw new IllegalArgumentException( "'" + f.name() + "' can't be used in 'cid:'" ) ;
        }
        attachments = List.copyOf( attachments ) ;
        List<String> names = new ArrayList<>() ;
        images.forEach( f -> names.add( f.name() ) ) ;
        attachments.forEach( f -> names.add( f.name() ) ) ;
        if( names.stream().map( String::toLowerCase ).distinct().count() < names.size() || names.contains( "mail.json" ) ) {
            throw new IllegalArgumentException( "The files of a mail need different names, and not 'mail.json'" ) ;
        }
    }

    public static Mail of( String id, String subject ) {
        return new Mail( id, subject, null, null, List.of(), List.of(), null ) ;
    }

    public Mail withText( String text ) { return new Mail( id, subject, text, html, images, attachments, link ) ; }
    public Mail withHtml( String html ) { return new Mail( id, subject, text, html, images, attachments, link ) ; }
    public Mail withLink( String link ) { return new Mail( id, subject, text, html, images, attachments, link ) ; }

    public Mail withImage( String name, byte[] content ) {
        return new Mail( id, subject, text, html, plus( images, name, content ), attachments, link ) ;
    }

    public Mail withAttachment( String name, byte[] content ) {
        return new Mail( id, subject, text, html, images, plus( attachments, name, content ), link ) ;
    }

    private static List<File> plus( List<File> files, String name, byte[] content ) {
        List<File> all = new ArrayList<>( files ) ;
        all.add( new File( name, content ) ) ;
        return all ;
    }
}
