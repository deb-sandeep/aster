package com.sandy.aster.aihub.endpoints.live;

import com.sandy.aster.aihub.service.schedule.LiveView;
import com.sandy.aster.aihub.service.schedule.Scheduler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Shows browsers what goes on. Each message has everything that the page
 * shows, so it can't drift from the truth, whatever gets lost.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class LiveSocket extends TextWebSocketHandler {

    // Aster's gateway refuses 64 KB
    private static final int MAX_BYTES = 60_000 ;
    private static final long PAUSE_MS = 250 ;
    // A sign of life, so that the page notices a dead connection
    private static final long QUIET_MS = 10_000 ;
    // Logging out doesn't end a WebSocket. The page connects again, if it still may
    private static final long LIFETIME_MS = 5 * 60_000 ;

    private final Scheduler scheduler ;
    private final ObjectMapper mapper ;

    /** One thread for each browser, so that a slow one holds up nobody else. */
    @Override
    public void afterConnectionEstablished( WebSocketSession session ) {
        Thread.ofVirtual().name( "live-" + session.getId() ).start( () -> show( session ) ) ;
    }

    private void show( WebSocketSession session ) {
        long begin = System.currentTimeMillis() ;
        long sentAt = 0 ;
        long sent = -1 ;
        try {
            while( session.isOpen() && System.currentTimeMillis() - begin < LIFETIME_MS ) {
                long version = scheduler.version() ;
                if( version != sent || System.currentTimeMillis() - sentAt > QUIET_MS ) {
                    session.sendMessage( new TextMessage( write( scheduler.view() ) ) ) ;
                    sent = version ;
                    sentAt = System.currentTimeMillis() ;
                }
                Thread.sleep( PAUSE_MS ) ;
            }
            session.close( CloseStatus.NORMAL ) ;
        }
        catch( IOException | IllegalStateException e ) {
            log.debug( "Live connection ended: {}", e.toString() ) ;
            closeQuietly( session ) ;
        }
        catch( InterruptedException e ) {
            Thread.currentThread().interrupt() ;
        }
    }

    private String write( LiveView view ) {
        LiveView v = view ;
        String text = mapper.writeValueAsString( v ) ;
        for( int shown = 20 ; text.getBytes( StandardCharsets.UTF_8 ).length > MAX_BYTES && shown > 0 ; shown /= 2 ) {
            v = new LiveView( v.at(), v.stopped(), v.waitingTotal(), v.runningTotal(), v.paidToday(), v.gateways(), v.models(),
                              first( v.running(), shown ), first( v.waiting(), shown ), first( v.ended(), shown ), v.minutes() ) ;
            text = mapper.writeValueAsString( v ) ;
        }
        return text ;
    }

    private static <T> List<T> first( List<T> list, int count ) { return list.subList( 0, Math.min( count, list.size() ) ) ; }

    private static void closeQuietly( WebSocketSession session ) {
        try { session.close( CloseStatus.SERVER_ERROR ) ; }
        catch( IOException | IllegalStateException e ) { log.debug( "Already closed" ) ; }
    }
}
