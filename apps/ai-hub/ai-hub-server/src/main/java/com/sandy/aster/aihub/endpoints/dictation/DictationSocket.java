package com.sandy.aster.aihub.endpoints.dictation;

import com.sandy.aster.aihub.service.dictation.Dictation;
import com.sandy.aster.aihub.service.dictation.Dictations;
import com.sandy.aster.core.api.AsterException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

/**
 * Hears a browser, and sends it the text as it grows. First comes the ticket,
 * then the sound, and then the end.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class DictationSocket extends AbstractWebSocketHandler {

    private static final String DICTATION = "dictation" ;
    private static final int MAX_BYTES = 64_000 ;
    private static final long TICKET_MS = 10_000 ;

    private final Dictations dictations ;
    private final ObjectMapper mapper ;

    @Override
    public void afterConnectionEstablished( WebSocketSession session ) {
        session.setBinaryMessageSizeLimit( MAX_BYTES ) ;
        Thread.ofVirtual().start( () -> closeWithoutTicket( session ) ) ;
    }

    private void closeWithoutTicket( WebSocketSession session ) {
        try { Thread.sleep( TICKET_MS ) ; }
        catch( InterruptedException e ) { return ; }
        if( dictationOf( session ) == null ) close( session ) ;
    }

    @Override
    protected void handleTextMessage( WebSocketSession session, TextMessage message ) {
        JsonNode m ;
        try {
            m = mapper.readTree( message.getPayload() ) ;
        }
        catch( JacksonException e ) {
            fail( session, "A message isn't JSON" ) ;
            return ;
        }
        Dictation d = dictationOf( session ) ;
        if( d == null ) begin( session, m.path( "ticket" ).asString( null ) ) ;
        else if( m.path( "cancel" ).asBoolean( false ) ) {
            d.cancel() ;
            close( session ) ;
        }
        else if( m.path( "end" ).asBoolean( false ) ) d.end() ;
    }

    private void begin( WebSocketSession session, String ticket ) {
        try {
            session.getAttributes().put( DICTATION, dictations.begin( ticket, new Dictation.Listener() {
                @Override public void hears( String settled, String newest ) {
                    send( session, Map.of( "state", "hears", "settled", settled, "newest", newest ) ) ;
                }
                @Override public void done( Long job, String text ) {
                    Map<String, Object> m = new TreeMap<>( Map.of( "state", "done", "text", text ) ) ;
                    if( job != null ) m.put( "job", job ) ;
                    send( session, m ) ;
                    close( session ) ;
                }
                @Override public void failed( String reason ) { fail( session, reason ) ; }
            } ) ) ;
            send( session, Map.of( "state", "ready" ) ) ;
        }
        catch( AsterException e ) {
            fail( session, e.getMessage() ) ;
        }
    }

    @Override
    protected void handleBinaryMessage( WebSocketSession session, BinaryMessage message ) {
        Dictation d = dictationOf( session ) ;
        if( d == null ) fail( session, "The ticket must come first" ) ;
        else d.add( message.getPayload() ) ;
    }

    /** What was said is kept, whether somebody waits for the text or not. */
    @Override
    public void afterConnectionClosed( WebSocketSession session, CloseStatus status ) {
        Dictation d = dictationOf( session ) ;
        if( d != null ) d.end() ;
    }

    private static Dictation dictationOf( WebSocketSession session ) { return (Dictation)session.getAttributes().get( DICTATION ) ; }

    private void fail( WebSocketSession session, String reason ) {
        send( session, Map.of( "state", "failed", "reason", reason ) ) ;
        close( session ) ;
    }

    private void send( WebSocketSession session, Map<String, Object> message ) {
        synchronized( session ) {
            try {
                if( session.isOpen() ) session.sendMessage( new TextMessage( mapper.writeValueAsString( message ) ) ) ;
            }
            catch( IOException | IllegalStateException e ) {
                log.debug( "The browser has gone: {}", e.toString() ) ;
            }
        }
    }

    private static void close( WebSocketSession session ) {
        try { session.close( CloseStatus.NORMAL ) ; }
        catch( IOException | IllegalStateException e ) { log.debug( "Already closed" ) ; }
    }
}
