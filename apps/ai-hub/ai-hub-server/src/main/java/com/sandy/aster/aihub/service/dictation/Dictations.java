package com.sandy.aster.aihub.service.dictation;

import com.sandy.aster.aihub.service.ask.AskReader;
import com.sandy.aster.aihub.service.ask.AskService;
import com.sandy.aster.aihub.service.ask.HubException;
import com.sandy.aster.aihub.service.ask.JobView;
import com.sandy.aster.aihub.service.ask.Speech;
import com.sandy.aster.aihub.service.audit.TrafficFiles;
import com.sandy.aster.aihub.service.dictation.Dictation.Listener;
import com.sandy.aster.aihub.service.dictation.Dictation.Result;
import com.sandy.aster.aihub.service.provider.CallFailedException;
import com.sandy.aster.aihub.service.provider.ModelCall;
import com.sandy.aster.aihub.service.provider.ModelClient;
import com.sandy.aster.aihub.service.provider.Recording;
import com.sandy.aster.aihub.service.setup.AppSetup.ModelUse;
import com.sandy.aster.aihub.service.setup.CentralSetup;
import com.sandy.aster.aihub.service.setup.CentralSetup.Model;
import com.sandy.aster.aihub.service.setup.Needs;
import com.sandy.aster.aihub.service.setup.SetupService;
import com.sandy.aster.aihub.service.setup.SetupSet;
import com.sandy.aster.core.api.AsterException;
import com.sandy.aster.core.api.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lets browsers speak to the hub directly. They have no key. Their
 * application, which has one, gets them a ticket for a single dictation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class Dictations {

    private static final Duration VALID = Duration.ofMinutes( 1 ) ;
    private static final Duration PATIENCE = Duration.ofMinutes( 1 ) ;
    private static final int MAX_TICKETS = 1000 ;
    private static final int MAX_AT_ONCE = 20 ;
    // While somebody speaks, a late text is worth nothing
    private static final ModelUse QUICKLY = new ModelUse( true, 1, 10, 0, false, null, null, null, false, false, 0, 0, null ) ;

    /** @param maxSeconds A dictation ends by itself then */
    public record Ticket( String ticket, long validSeconds, int maxSeconds ) {}

    private record Pending( long appId, Speech speech, Instant until ) {}

    private final AskReader reader ;
    private final AskService asks ;
    private final SetupService setup ;
    private final ModelClient client ;
    private final Clock clock ;

    private final SecureRandom random = new SecureRandom() ;
    private final Map<String, Pending> tickets = new ConcurrentHashMap<>() ;
    private final AtomicInteger open = new AtomicInteger() ;

    /** Fails if the dictation couldn't be written down. */
    public Ticket ticket( long appId, Speech speech ) {
        asks.checkSpeech( appId, speech.root() ) ;
        Instant now = clock.instant() ;
        tickets.values().removeIf( p -> p.until().isBefore( now ) ) ;
        if( tickets.size() >= MAX_TICKETS ) throw busy() ;
        byte[] bytes = new byte[ 32 ] ;
        random.nextBytes( bytes ) ;
        String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString( bytes ) ;
        tickets.put( ticket, new Pending( appId, speech, now.plus( VALID ) ) ) ;
        return new Ticket( ticket, VALID.toSeconds(), Dictation.MAX_SECONDS ) ;
    }

    /** @return The first root of the application that writes speech down. Empty if it has none */
    public Optional<String> firstRoot( long appId ) {
        SetupSet set = setup.current() ;
        return setup.app( appId ).setup().roots().keySet().stream()
                    .filter( r -> set.routeOf( appId, r, Needs.SPEECH ).filter( route -> !route.entry().isEmpty() ).isPresent() ).findFirst() ;
    }

    /** Begins a dictation, and uses up the ticket. */
    public Dictation begin( String ticket, Listener listener ) {
        Pending p = ticket == null ? null : tickets.remove( ticket ) ;
        if( p == null || p.until().isBefore( clock.instant() ) ) throw new InvalidRequestException( "The ticket isn't valid, or no longer" ) ;
        if( open.incrementAndGet() > MAX_AT_ONCE ) {
            open.decrementAndGet() ;
            throw busy() ;
        }
        Dictation d = new Dictation( new HubWriter( p ), listener ) ;
        Thread.ofVirtual().name( "dictation" ).start( () -> {
            try { d.run() ; }
            finally { open.decrementAndGet() ; }
        } ) ;
        return d ;
    }

    private static HubException busy() { return new HubException( HttpStatus.TOO_MANY_REQUESTS, "Too many people are dictating", null ) ; }

    @RequiredArgsConstructor
    private class HubWriter implements Dictation.Writer {

        private final Pending p ;

        /** Goes past the queue and the audit. Only the whole recording is a job. */
        @Override
        public String write( byte[] samples, String textBefore ) throws InterruptedException {
            SetupSet set = setup.current() ;
            String name = set.routeOf( p.appId(), p.speech().root(), Needs.SPEECH ).map( r -> r.entry().isEmpty() ? null : r.entry().getFirst() ).orElse( null ) ;
            if( name == null ) return null ;
            CentralSetup central = set.getCentral() ;
            Model model = central.models().get( name ) ;
            byte[] wav = Sound.wav( samples ) ;
            Recording recording = new Recording( "audio/wav", TrafficFiles.hash( wav ), wav, hint( textBefore ), p.speech().language() ) ;
            ModelCall call = new ModelCall( central.gateways().get( model.gateway() ), set.keyOf( model.gateway() ), model,
                                            model.modelId() == null ? name : model.modelId(), QUICKLY, List.of(), null, recording ) ;
            try {
                return client.read( call, client.await( call, client.start( call ) ) ).text() ;
            }
            catch( CallFailedException e ) {
                log.debug( "No text while somebody speaks: {}", e.getMessage() ) ;
                return null ;
            }
        }

        /** The text before helps with what follows. Its end counts most, and comes last. */
        private String hint( String textBefore ) {
            String hint = p.speech().hint() ;
            if( textBefore.isEmpty() ) return hint ;
            String end = textBefore.substring( Math.max( 0, textBefore.length() - 300 ) ) ;
            return hint == null ? end : hint + ". " + end ;
        }

        @Override
        public Result finish( byte[] samples ) {
            try {
                long job = asks.submit( p.appId(), reader.readRecording( p.speech(), Sound.wav( samples ), false ) ) ;
                JobView view = asks.await( p.appId(), job, PATIENCE ) ;
                if( view.state().equals( "DONE" ) ) return new Result( job, view.text(), null ) ;
                return new Result( job, null, view.failure() == null ? "It isn't written down yet. Job " + job + " goes on" : view.failure().reason() ) ;
            }
            catch( AsterException e ) {
                return new Result( null, null, e.getMessage() ) ;
            }
        }
    }
}
