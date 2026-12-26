package com.sandy.aster.gateway.service.alert;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.gateway.dao.alert.Severity;
import com.sandy.aster.gateway.service.alert.AlertService.Report;
import com.sandy.aster.gateway.service.alert.AlertService.Source;
import com.sandy.aster.gateway.service.session.UserRoles;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Takes in what applications report. Each leaves files in a folder of its own,
 * so nothing gets lost while the gateway is down.
 */
@Slf4j
@Component
public class AlertInbox {

    private static final String SUFFIX = ".json" ;
    private static final int MAX_AT_ONCE = 500 ;
    private static final long MAX_BYTES = 64 * 1024 ;
    private static final int MAX_TITLE = 200 ;
    private static final int MAX_DETAIL = 10_000 ;

    private static final String APP_ID = "[a-z0-9][a-z0-9-]{0,63}" ;
    private static final String KEY = "[A-Za-z0-9][A-Za-z0-9._/-]{0,99}" ;
    private static final String ROLE = "[a-z0-9][a-z0-9-]{0,63}" ;
    private static final String LINK = "[A-Za-z0-9][A-Za-z0-9._~/?=&%+-]{0,400}" ;

    private final Path root ;
    private final ObjectMapper mapper ;
    private final AlertService alerts ;

    public AlertInbox( AsterProperties aster, ObjectMapper mapper, AlertService alerts ) {
        this.root = aster.home().resolve( "alerts" ) ;
        this.mapper = mapper ;
        this.alerts = alerts ;
    }

    @Scheduled( fixedDelay = 5_000 )
    public synchronized void takeIn() {
        for( Path folder : list( root ) ) {
            String appId = folder.getFileName().toString() ;
            if( !appId.matches( APP_ID ) || appId.equals( UserRoles.GATEWAY ) || !Files.isDirectory( folder ) ) continue ;
            try {
                // The names are in the order of the events
                list( folder ).stream().filter( f -> f.toString().endsWith( SUFFIX ) ).sorted().limit( MAX_AT_ONCE )
                              .forEach( f -> takeIn( appId, f ) ) ;
            }
            catch( RuntimeException e ) {
                // The rest waits, or a problem could begin after it has ended
                log.error( "Can't take in the alerts of {}. They stay in its folder.", appId, e ) ;
            }
        }
    }

    private void takeIn( String appId, Path file ) {
        try {
            try {
                if( Files.size( file ) > MAX_BYTES ) throw new IllegalArgumentException( "It is too long" ) ;
                record( appId, mapper.readTree( Files.readString( file ) ) ) ;
            }
            catch( JacksonException | DateTimeException | IllegalArgumentException | java.nio.charset.CharacterCodingException e ) {
                log.warn( "{} reported an alert that can't be read, kept as {}.bad: {}", appId, file, e.getMessage() ) ;
                Files.move( file, file.resolveSibling( file.getFileName() + ".bad" ), StandardCopyOption.REPLACE_EXISTING ) ;
                return ;
            }
            // Last. If it is taken in twice, the second time changes nothing
            Files.delete( file ) ;
        }
        catch( IOException e ) {
            throw new IllegalStateException( "Can't use " + file, e ) ;
        }
    }

    private void record( String appId, JsonNode event ) {
        Source source = new Source( appId, false, required( event, "key", KEY ) ) ;
        Instant at = Instant.parse( required( event, "at", ".+" ) ) ;
        if( at.isAfter( Instant.now() ) ) at = Instant.now() ;

        switch( required( event, "event", "raise|resolve" ) ) {
            case "resolve" -> alerts.resolve( source, at ) ;
            default -> {
                String severity = required( event, "severity", "info|warning|error|critical" ) ;
                // One line, since it also becomes the subject of a mail
                String title = required( event, "title", "(?s).+" ).replaceAll( "[\\s\\p{Cntrl}]+", " " ).strip() ;
                if( title.isEmpty() ) throw new IllegalArgumentException( "It has no title" ) ;
                String link = optional( event, "link", LINK ) ;
                if( link != null && ( link.contains( ".." ) || link.contains( "//" ) ) ) {
                    throw new IllegalArgumentException( "Its link isn't a page of the application" ) ;
                }
                alerts.raise( source, new Report( Severity.valueOf( severity.toUpperCase( Locale.ROOT ) ),
                                                  shorten( title, MAX_TITLE ),
                                                  shorten( optional( event, "detail", "(?s).*" ), MAX_DETAIL ),
                                                  link == null ? null : "/apps/" + appId + "/" + link,
                                                  optional( event, "role", ROLE ) ), at ) ;
            }
        }
    }

    private String required( JsonNode event, String field, String pattern ) {
        String value = optional( event, field, pattern ) ;
        if( value == null ) throw new IllegalArgumentException( "It has no " + field ) ;
        return value ;
    }

    private String optional( JsonNode event, String field, String pattern ) {
        String value = event.path( field ).asString( "" ) ;
        if( value.isEmpty() ) return null ;
        if( !value.matches( pattern ) ) throw new IllegalArgumentException( "Its " + field + " isn't valid" ) ;
        return value ;
    }

    private String shorten( String s, int max ) {
        return s == null || s.length() <= max ? s : s.substring( 0, max - 1 ) + "…" ;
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
