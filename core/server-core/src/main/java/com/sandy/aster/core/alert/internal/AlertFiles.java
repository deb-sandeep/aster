package com.sandy.aster.core.alert.internal;

import com.sandy.aster.core.alert.Alert;
import com.sandy.aster.core.alert.Alerts;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Leaves one file per event, which the gateway takes in and deletes. */
@Slf4j
class AlertFiles implements Alerts {

    private final Path folder ;
    private final ObjectMapper mapper ;
    private long lastTime ;

    AlertFiles( Path folder, ObjectMapper mapper ) {
        this.folder = folder ;
        this.mapper = mapper ;
    }

    @Override
    public void raise( Alert alert ) {
        Map<String, Object> event = new LinkedHashMap<>() ;
        event.put( "event", "raise" ) ;
        event.put( "key", alert.key() ) ;
        event.put( "severity", alert.severity().name().toLowerCase( Locale.ROOT ) ) ;
        event.put( "title", alert.title() ) ;
        event.put( "detail", alert.detail() ) ;
        event.put( "link", alert.link() ) ;
        event.put( "role", alert.role() ) ;
        write( event ) ;
    }

    @Override
    public void resolve( String key ) {
        Alert.checkKey( key ) ;
        Map<String, Object> event = new LinkedHashMap<>() ;
        event.put( "event", "resolve" ) ;
        event.put( "key", key ) ;
        write( event ) ;
    }

    private synchronized void write( Map<String, Object> event ) {
        // Never the same time twice, since the gateway goes by it. The names sort in this order
        lastTime = Math.max( lastTime + 1, System.currentTimeMillis() ) ;
        event.put( "at", Instant.ofEpochMilli( lastTime ).toString() ) ;
        String name = "%015d-%s".formatted( lastTime, UUID.randomUUID() ) ;
        try {
            Files.createDirectories( folder ) ;
            Path temp = folder.resolve( name + ".tmp" ) ;
            try {
                Files.writeString( temp, mapper.writeValueAsString( event ) ) ;
                Files.move( temp, folder.resolve( name + ".json" ), StandardCopyOption.ATOMIC_MOVE ) ;
            }
            finally {
                Files.deleteIfExists( temp ) ;
            }
        }
        catch( IOException | RuntimeException e ) {
            log.error( "Can't report {}", event, e ) ;
        }
    }
}
