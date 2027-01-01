package com.sandy.aster.aihub.endpoints.rest.v1;

import com.sandy.aster.aihub.service.ask.Ask;
import com.sandy.aster.aihub.service.ask.AskReader;
import com.sandy.aster.aihub.service.ask.AskService;
import com.sandy.aster.aihub.service.ask.Due;
import com.sandy.aster.aihub.service.ask.HubException;
import com.sandy.aster.aihub.service.ask.JobView;
import com.sandy.aster.aihub.service.setup.SetupService;
import com.sandy.aster.aihub.service.usage.UsageService;
import com.sandy.aster.aihub.service.usage.UsageService.OwnUse;
import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.AsterException;
import com.sandy.aster.core.api.InvalidRequestException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.time.Duration;

/** The API for applications. The key has been checked. */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping( "/v1" )
public class CallerAPIs {

    private static final Duration PATIENCE = Duration.ofMinutes( 5 ) ;
    private static final int MAX_WAIT_SECONDS = 60 ;
    private static final String RETRY_SECONDS = "30" ;

    private final AskReader reader ;
    private final AskService asks ;
    private final UsageService usage ;
    private final SetupService setup ;
    private final OpenAiFormat openAi ;

    @PostMapping( "/Ask" )
    public ResponseEntity<AR<JobView>> ask( @RequestAttribute( KeyInterceptor.APP_ID ) long appId, HttpServletRequest request,
                                            HttpServletResponse response ) throws IOException {
        JobView job = answer( appId, reader.read( reader.body( request.getInputStream() ) ), response ) ;
        return AR.success( job ) ;
    }

    @PostMapping( "/Job" )
    public ResponseEntity<AR<JobView>> submit( @RequestAttribute( KeyInterceptor.APP_ID ) long appId, HttpServletRequest request,
                                               HttpServletResponse response ) throws IOException {
        long id = submit( appId, reader.read( reader.body( request.getInputStream() ) ), response ) ;
        AR<JobView> body = AR.success( asks.await( appId, id, Duration.ZERO ) ).getBody() ;
        return ResponseEntity.status( HttpStatus.ACCEPTED ).body( body ) ;
    }

    @GetMapping( "/Job/{id}" )
    public ResponseEntity<AR<JobView>> job( @RequestAttribute( KeyInterceptor.APP_ID ) long appId, @PathVariable long id,
                                            @RequestParam( defaultValue = "0" ) int wait ) {
        if( wait < 0 || wait > MAX_WAIT_SECONDS ) throw new InvalidRequestException( "'wait' must be from 0 to " + MAX_WAIT_SECONDS ) ;
        return AR.success( asks.await( appId, id, Duration.ofSeconds( wait ) ) ) ;
    }

    @DeleteMapping( "/Job/{id}" )
    public ResponseEntity<AR<JobView>> cancel( @RequestAttribute( KeyInterceptor.APP_ID ) long appId, @PathVariable long id ) {
        asks.cancel( appId, id ) ;
        return AR.success( asks.await( appId, id, Duration.ofSeconds( 5 ) ) ) ;
    }

    @GetMapping( "/Usage" )
    public ResponseEntity<AR<OwnUse>> usage( @RequestAttribute( KeyInterceptor.APP_ID ) long appId ) {
        return AR.success( usage.ownUse( setup.app( appId ) ) ) ;
    }

    @PostMapping( "/chat/completions" )
    public ResponseEntity<Object> chat( @RequestAttribute( KeyInterceptor.APP_ID ) long appId, HttpServletRequest request,
                                        HttpServletResponse response ) throws IOException {
        try {
            JsonNode body = reader.body( request.getInputStream() ) ;
            JobView job = answer( appId, reader.read( openAi.toAsk( body ) ), response ) ;
            return ResponseEntity.ok( openAi.fromJob( job, body.path( "model" ).asString( "" ), System.currentTimeMillis() / 1000 ) ) ;
        }
        catch( AsterException e ) {
            return ResponseEntity.status( e.getStatus() ).body( openAi.error( e.getStatus(), e.getMessage() ) ) ;
        }
    }

    private long submit( long appId, Ask ask, HttpServletResponse response ) {
        try {
            long id = asks.submit( appId, ask ) ;
            response.setHeader( "X-AI-Hub-Job", String.valueOf( id ) ) ;
            return id ;
        }
        catch( HubException e ) {
            if( e.getStatus() == HttpStatus.TOO_MANY_REQUESTS || e.getStatus() == HttpStatus.SERVICE_UNAVAILABLE ) {
                response.setHeader( "Retry-After", RETRY_SECONDS ) ;
            }
            throw e ;
        }
    }

    private JobView answer( long appId, Ask ask, HttpServletResponse response ) {
        if( ask.due() != Due.NOW ) throw new InvalidRequestException( "'when' can only be now if you wait for the answer. Use Job" ) ;
        long id = submit( appId, ask, response ) ;
        JobView job = asks.await( appId, id, PATIENCE ) ;
        return switch( job.state() ) {
            case "DONE" -> job ;
            case "FAILED" -> throw new HubException( HttpStatus.BAD_GATEWAY, "No model gave a usable answer: "
                                                     + ( job.failure() == null ? "unknown" : job.failure().reason() ), job ) ;
            case "CANCELLED" -> throw new HubException( HttpStatus.BAD_GATEWAY, "The job was cancelled", job ) ;
            default -> throw new HubException( HttpStatus.GATEWAY_TIMEOUT, "No answer yet. Job " + id + " goes on", job ) ;
        } ;
    }
}
