package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.gateway.dao.mail.Mail;
import com.sandy.aster.gateway.service.session.UserRoles;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.LongPredicate;
import java.util.stream.Stream;

/** The complete mails, one file for each, as mail programs know them. */
@Component
class MailFiles {

    private static final DateTimeFormatter FOLDER = DateTimeFormatter.ofPattern( "yyyy-MM" ) ;
    private static final String SUFFIX = ".eml" ;

    private final Path root ;

    MailFiles( AsterProperties aster ) {
        this.root = aster.home().resolve( "data" ).resolve( UserRoles.GATEWAY ).resolve( "mail" ) ;
    }

    String folderOfToday() {
        return FOLDER.format( LocalDate.now() ) ;
    }

    Path fileOf( Mail mail ) {
        return root.resolve( mail.getFolder() ).resolve( mail.getId() + SUFFIX ) ;
    }

    /** @return The size of the file */
    long write( Mail mail, MimeMessage message ) {
        Path file = fileOf( mail ) ;
        Path temp = file.resolveSibling( mail.getId() + ".tmp" ) ;
        try {
            Files.createDirectories( file.getParent() ) ;
            try( OutputStream out = Files.newOutputStream( temp ) ) {
                message.writeTo( out ) ;
            }
            Files.move( temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING ) ;
            return Files.size( file ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( "Can't write " + file, e ) ;
        }
        catch( MessagingException e ) {
            throw new IllegalStateException( "Can't write " + file, e ) ;
        }
    }

    boolean exists( Mail mail ) {
        return Files.isRegularFile( fileOf( mail ) ) ;
    }

    MimeMessage read( Mail mail ) throws IOException, MessagingException {
        try( InputStream in = Files.newInputStream( fileOf( mail ) ) ) {
            return MailMessages.read( in ) ;
        }
    }

    void delete( Mail mail ) {
        try {
            Files.deleteIfExists( fileOf( mail ) ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }

    /**
     * Deletes files without a mail, such as of one that couldn't be saved.
     *
     * @param before Newer ones stay, since their mail may be about to be saved
     */
    void deleteOthers( Instant before, LongPredicate isKnown ) {
        for( Path folder : list( root ) ) {
            for( Path file : list( folder ) ) {
                String id = file.getFileName().toString().replaceAll( "\\.(eml|tmp)$", "" ) ;
                if( !id.matches( "\\d{1,18}" ) ) continue ;
                try {
                    if( Files.getLastModifiedTime( file ).toInstant().isBefore( before ) &&
                        ( file.toString().endsWith( ".tmp" ) || !isKnown.test( Long.parseLong( id ) ) ) ) {
                        Files.delete( file ) ;
                    }
                }
                catch( IOException e ) {
                    throw new UncheckedIOException( e ) ;
                }
            }
        }
    }

    private List<Path> list( Path folder ) {
        if( !Files.isDirectory( folder ) ) return List.of() ;
        try( Stream<Path> files = Files.list( folder ) ) {
            return files.toList() ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }
}
