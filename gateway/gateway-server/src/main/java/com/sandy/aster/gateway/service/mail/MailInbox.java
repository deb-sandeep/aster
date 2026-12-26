package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.api.AsterException;
import com.sandy.aster.gateway.dao.mail.SenderKind;
import com.sandy.aster.gateway.service.mail.MailDraft.MailFile;
import com.sandy.aster.gateway.service.session.UserRoles;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Takes in the mails of applications. Each leaves folders in one of its own,
 * so nothing gets lost while the gateway is down.
 */
@Slf4j
@Component
public class MailInbox {

    private static final String SUFFIX = ".mail" ;
    private static final String APP_ID = "[a-z0-9][a-z0-9-]{0,63}" ;
    private static final String FILE_NAME = "[^\\p{Cntrl}/\\\\:.][^\\p{Cntrl}/\\\\:]{0,119}" ;
    private static final String LINK = "[A-Za-z0-9][A-Za-z0-9._~/?=&%+-]{0,400}" ;

    private final Path root ;
    private final ObjectMapper mapper ;
    private final MailService mails ;
    private final MailSettingsService settings ;

    public MailInbox( AsterProperties aster, ObjectMapper mapper, MailService mails, MailSettingsService settings ) {
        this.root = aster.home().resolve( "mail" ) ;
        this.mapper = mapper ;
        this.mails = mails ;
        this.settings = settings ;
    }

    @Scheduled( fixedDelay = 5_000 )
    public synchronized void takeIn() {
        // They wait until it is set up
        if( !settings.get().isComplete() ) return ;
        for( Path folder : list( root ) ) {
            String appId = folder.getFileName().toString() ;
            if( !appId.matches( APP_ID ) || appId.equals( UserRoles.GATEWAY ) ) continue ;
            try {
                for( Path mail : list( folder ).stream().filter( f -> f.toString().endsWith( SUFFIX ) ).sorted().toList() ) {
                    // The rest waits too
                    if( !mails.hasRoom( SenderKind.APP, appId ) ) break ;
                    takeIn( appId, mail ) ;
                }
            }
            catch( IOException | RuntimeException e ) {
                log.error( "Can't take in the mails of {}. They stay in its folder.", appId, e ) ;
            }
        }
    }

    private void takeIn( String appId, Path folder ) throws IOException {
        try {
            mails.queue( SenderKind.APP, appId, read( appId, folder ) ) ;
        }
        catch( JacksonException | IllegalArgumentException | CharacterCodingException | AsterException e ) {
            log.warn( "{} left a mail that can't be sent, kept as {}.bad: {}", appId, folder, e.getMessage() ) ;
            Path bad = folder.resolveSibling( folder.getFileName() + ".bad" ) ;
            FileSystemUtils.deleteRecursively( bad ) ;
            Files.move( folder, bad ) ;
            return ;
        }
        // Last. If it is taken in twice, its ID shows that it is known
        FileSystemUtils.deleteRecursively( folder ) ;
    }

    private MailDraft read( String appId, Path folder ) throws IOException {
        long[] left = { MailDraft.MAX_BYTES } ;
        JsonNode json = mapper.readTree( new String( read( folder, "mail.json", left ), StandardCharsets.UTF_8 ) ) ;
        String id = json.path( "id" ).asString( "" ) ;
        if( id.isEmpty() ) throw new IllegalArgumentException( "It has no ID" ) ;
        String link = json.path( "link" ).asString( "" ) ;
        if( !link.isEmpty() && ( !link.matches( LINK ) || link.contains( ".." ) || link.contains( "//" ) ) ) {
            throw new IllegalArgumentException( "Its link isn't a page of the application" ) ;
        }
        return new MailDraft( id, json.path( "subject" ).asString( "" ), json.path( "text" ).asString( "" ),
                              json.path( "html" ).asString( "" ), files( folder, json.path( "inline" ), left ),
                              files( folder, json.path( "attachments" ), left ),
                              link.isEmpty() ? null : "/apps/" + appId + "/" + link ) ;
    }

    private List<MailFile> files( Path folder, JsonNode names, long[] left ) throws IOException {
        List<MailFile> all = new ArrayList<>() ;
        for( JsonNode n : names ) {
            String name = n.asString( "" ) ;
            all.add( new MailFile( name, read( folder, name, left ) ) ) ;
        }
        return all ;
    }

    private byte[] read( Path folder, String name, long[] left ) throws IOException {
        if( !name.matches( FILE_NAME ) ) throw new IllegalArgumentException( "One of its files has a name that isn't valid" ) ;
        Path file = folder.resolve( name ) ;
        // No links, which could lead anywhere
        if( !Files.isRegularFile( file, LinkOption.NOFOLLOW_LINKS ) ) throw new IllegalArgumentException( name + " is missing" ) ;
        left[ 0 ] -= Files.size( file ) ;
        if( left[ 0 ] < 0 ) throw new MailTooLargeException() ;
        return Files.readAllBytes( file ) ;
    }

    private List<Path> list( Path folder ) {
        if( !Files.isDirectory( folder ) ) return List.of() ;
        try( Stream<Path> files = Files.list( folder ) ) {
            return files.toList() ;
        }
        catch( IOException e ) {
            log.warn( "Can't read {}", folder, e ) ;
            return List.of() ;
        }
    }
}
