package com.sandy.aster.aihub.endpoints.rest.admin;

import com.sandy.aster.aihub.service.EventLog;
import com.sandy.aster.aihub.service.ask.AskReader;
import com.sandy.aster.aihub.service.ask.AskService;
import com.sandy.aster.aihub.service.ask.JobView;
import com.sandy.aster.aihub.service.ask.Speech;
import com.sandy.aster.aihub.service.dictation.Dictations;
import com.sandy.aster.aihub.service.dictation.Dictations.Ticket;
import com.sandy.aster.aihub.service.schedule.Scheduler;
import com.sandy.aster.aihub.service.setup.SetupService;
import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.Duration;

/** What an operator does while the hub works. */
@RestController
@RequiredArgsConstructor
@RequestMapping( "/Control" )
public class ControlAPIs {

    private static final int MAX_WAIT_SECONDS = 60 ;

    public record PassThroughReq( String model, boolean on ) {}

    public record ModelReq( String model ) {}

    private final Scheduler scheduler ;
    private final SetupService setup ;
    private final AskReader reader ;
    private final AskService asks ;
    private final EventLog events ;
    private final Dictations dictations ;

    @PostMapping( "/Terminate/{job}" )
    public ResponseEntity<AR<String>> terminate( @PathVariable long job ) {
        if( !scheduler.terminate( job ) ) throw new ConflictException( "No model is working on this job" ) ;
        events.record( "REQUEST_TERMINATED", "Job " + job, null ) ;
        return AR.success() ;
    }

    @PostMapping( "/Cancel/{job}" )
    public ResponseEntity<AR<String>> cancel( @PathVariable long job ) {
        if( !scheduler.cancel( job ) ) throw new ConflictException( "The job has ended" ) ;
        events.record( "JOB_CANCELLED", "Job " + job, null ) ;
        return AR.success() ;
    }

    @PutMapping( "/PassThrough" )
    public ResponseEntity<AR<String>> passThrough( @RequestBody PassThroughReq req ) {
        checkModel( req.model() ) ;
        scheduler.passThrough( req.model(), req.on(), events.userName() ) ;
        events.record( req.on() ? "PASS_THROUGH_ON" : "PASS_THROUGH_OFF", req.model(), null ) ;
        return AR.success() ;
    }

    @PostMapping( "/Release" )
    public ResponseEntity<AR<String>> release( @RequestBody ModelReq req ) {
        checkModel( req.model() ) ;
        scheduler.release( req.model() ) ;
        events.record( "MODEL_RELEASED", req.model(), null ) ;
        return AR.success() ;
    }

    /** Asks as an application would. */
    @PostMapping( "/Try/{app}" )
    public ResponseEntity<AR<Long>> tryIt( @PathVariable long app, HttpServletRequest request ) throws IOException {
        return AR.success( asks.submit( app, reader.read( reader.body( request.getInputStream() ) ) ) ) ;
    }

    /** Lets the page dictate as the application would. */
    @PostMapping( "/Dictation/{app}" )
    public ResponseEntity<AR<Ticket>> dictate( @PathVariable long app ) {
        String root = dictations.firstRoot( app ).orElseThrow( () -> new InvalidRequestException(
                "This application has no root for speech. Add one that starts on a model of a Whisper gateway" ) ) ;
        return AR.success( dictations.ticket( app, new Speech( root, null, null, "try-it", null, null ) ) ) ;
    }

    @GetMapping( "/Try/{app}/{job}" )
    public ResponseEntity<AR<JobView>> result( @PathVariable long app, @PathVariable long job, @RequestParam( defaultValue = "0" ) int wait ) {
        return AR.success( asks.await( app, job, Duration.ofSeconds( Math.clamp( wait, 0, MAX_WAIT_SECONDS ) ) ) ) ;
    }

    private void checkModel( String name ) {
        if( name == null || !setup.current().getCentral().models().containsKey( name ) ) throw new NotFoundException( "There is no such model" ) ;
    }
}
