package com.sandy.aster.core.mail.internal;

import com.sandy.aster.core.mail.Mail;
import com.sandy.aster.core.mail.Mails;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Leaves one folder per mail, which the gateway takes in and deletes. */
class MailFolders implements Mails {

    private final Path root ;
    private final ObjectMapper mapper ;

    MailFolders( Path root, ObjectMapper mapper ) {
        this.root = root ;
        this.mapper = mapper ;
    }

    @Override
    public void send( Mail mail ) {
        if( isEmpty( mail.text() ) && isEmpty( mail.html() ) ) {
            throw new IllegalArgumentException( "Mail " + mail.id() + " has neither text nor HTML" ) ;
        }
        Instant now = Instant.now() ;
        Map<String, Object> json = new LinkedHashMap<>() ;
        json.put( "id", mail.id() ) ;
        json.put( "subject", mail.subject() ) ;
        json.put( "text", mail.text() ) ;
        json.put( "html", mail.html() ) ;
        json.put( "inline", namesOf( mail.images() ) ) ;
        json.put( "attachments", namesOf( mail.attachments() ) ) ;
        json.put( "link", mail.link() ) ;
        json.put( "at", now.toString() ) ;

        String name = "%015d-%s".formatted( now.toEpochMilli(), UUID.randomUUID() ) ;
        Path temp = root.resolve( name + ".tmp" ) ;
        try {
            Files.createDirectories( temp ) ;
            try {
                for( Mail.File f : mail.images() ) Files.write( temp.resolve( f.name() ), f.content() ) ;
                for( Mail.File f : mail.attachments() ) Files.write( temp.resolve( f.name() ), f.content() ) ;
                Files.writeString( temp.resolve( "mail.json" ), mapper.writeValueAsString( json ) ) ;
                Files.move( temp, root.resolve( name + ".mail" ), StandardCopyOption.ATOMIC_MOVE ) ;
            }
            finally {
                FileSystemUtils.deleteRecursively( temp ) ;
            }
        }
        catch( IOException e ) {
            throw new UncheckedIOException( "Can't hand mail " + mail.id() + " to the gateway", e ) ;
        }
    }

    private boolean isEmpty( String s ) {
        return s == null || s.isBlank() ;
    }

    private List<String> namesOf( List<Mail.File> files ) {
        return files.stream().map( Mail.File::name ).toList() ;
    }
}
