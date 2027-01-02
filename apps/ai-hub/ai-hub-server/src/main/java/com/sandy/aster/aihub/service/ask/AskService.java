package com.sandy.aster.aihub.service.ask;

import com.sandy.aster.aihub.service.setup.Needs;
import com.sandy.aster.aihub.dao.JobDao;
import com.sandy.aster.aihub.dao.JobDao.AttemptRow;
import com.sandy.aster.aihub.dao.JobDao.JobRow;
import com.sandy.aster.aihub.dao.JobDao.NewJob;
import com.sandy.aster.aihub.service.ask.Ask.ImageData;
import com.sandy.aster.aihub.service.audit.AuditGuard;
import com.sandy.aster.aihub.service.audit.ImageLock;
import com.sandy.aster.aihub.service.audit.TrafficFiles;
import com.sandy.aster.aihub.service.provider.Message;
import com.sandy.aster.aihub.service.routing.Route;
import com.sandy.aster.aihub.service.schedule.LiveJob;
import com.sandy.aster.aihub.service.schedule.Scheduler;
import com.sandy.aster.aihub.service.setup.Routes;
import com.sandy.aster.aihub.service.setup.SetupService;
import com.sandy.aster.aihub.service.setup.SetupSet;
import com.sandy.aster.aihub.service.setup.SetupSet.App;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Takes requests of applications, and gives them their answers. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AskService {

    private final SetupService setup ;
    private final JobDao jobs ;
    private final TrafficFiles files ;
    private final ImageLock images ;
    private final AuditGuard guard ;
    private final Scheduler scheduler ;
    private final ObjectMapper mapper ;
    private final TransactionTemplate tx ;
    private final Clock clock ;

    /** @return The ID of the job, which can be an earlier one with the same ID of the caller */
    public long submit( long appId, Ask ask ) {
        SetupSet set = setup.current() ;
        App app = openApp( set, appId ) ;
        if( ask.callerId() != null ) {
            Long known = jobs.findByCallerId( appId, ask.callerId() ).map( JobRow::id ).orElse( null ) ;
            if( known != null ) return known ;
        }
        if( scheduler.waitingOf( appId ) >= app.bounds().maxWaiting() ) throw HubException.queueFull( app.bounds().maxWaiting() ) ;

        String excluded = excludedBy( app, ask ) ;
        String pinned = ask.model() == null ? null : pinned( set, app, ask ) ;
        checkRoot( set, app, ask, excluded, pinned ) ;
        String hash = hash( ask, pinned, excluded ) ;
        Instant now = clock.instant() ;
        NewJob row = new NewJob( appId, app.name(), ask.callerId(), ask.root(), ask.purpose(), ask.ref(), ask.due().name(), pinned, excluded,
                                 ask.follows(), hash, set.getCentralVersion(), app.setupVersion(), now ) ;
        long id ;
        try {
            id = store( row, ask, now ) ;
        }
        catch( DuplicateKeyException e ) {
            // The same request twice at the same moment
            return jobs.findByCallerId( appId, ask.callerId() ).map( JobRow::id ).orElseThrow( () -> e ) ;
        }
        LiveJob job = new LiveJob( jobs.find( id ).orElseThrow(), ask.needs() ) ;
        int cacheHours = app.setup().roots().get( ask.root() ).cacheHours() ;
        if( cacheHours == 0 || ask.fresh() || !answerFromCache( job, appId, hash, now.minus( Duration.ofHours( cacheHours ) ) ) ) scheduler.add( job ) ;
        return id ;
    }

    /** Fails if this application can't send anything now. */
    private App openApp( SetupSet set, long appId ) {
        App app = set.getApps().get( appId ) ;
        if( app == null || !app.enabled() ) throw new HubException( HttpStatus.FORBIDDEN, "This application is turned off", null ) ;
        if( guard.problem() != null ) throw HubException.cantWork( "Nothing can be sent now, because the audit can't be stored" ) ;
        return app ;
    }

    /** Fails if speech couldn't be written down now, so that nobody speaks in vain. */
    public void checkSpeech( long appId, String root ) {
        SetupSet set = setup.current() ;
        checkEntry( set, openApp( set, appId ), root, Needs.SPEECH ) ;
    }

    /** Waits until the job has ended, or the time is over. */
    public JobView await( long appId, long jobId, Duration patience ) {
        JobRow row = own( appId, jobId ) ;
        LiveJob live = scheduler.find( jobId ).orElse( null ) ;
        if( live != null ) {
            try {
                live.whenEnded().get( patience.toMillis(), TimeUnit.MILLISECONDS ) ;
            }
            catch( TimeoutException e ) {
                log.debug( "Job {} goes on", jobId ) ;
            }
            catch( ExecutionException e ) {
                throw HubException.cantWork( "The hub is being restarted. Job " + jobId + " goes on afterwards" ) ;
            }
            catch( InterruptedException e ) {
                Thread.currentThread().interrupt() ;
                throw HubException.cantWork( "The hub is being restarted" ) ;
            }
            row = own( appId, jobId ) ;
        }
        return view( row ) ;
    }

    public JobView view( JobRow row ) {
        if( row.state().equals( "WAITING" ) || row.state().equals( "RUNNING" ) ) return JobView.open( row.id(), row.state() ) ;
        if( row.prunedAt() != null ) {
            return new JobView( row.id(), row.state(), null, null, row.model(), lower( row.tier() ), row.attempts(), row.fromCache(), null, null,
                                null, null, "Its content was pruned" ) ;
        }
        try {
            return mapper.readValue( files.read( row.trafficPath(), "result" ), JobView.class ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( "The result of job " + row.id() + " can't be read", e ) ;
        }
    }

    /** @return False if it had ended */
    public boolean cancel( long appId, long jobId ) {
        own( appId, jobId ) ;
        return scheduler.cancel( jobId ) ;
    }

    private JobRow own( long appId, long jobId ) {
        return jobs.find( jobId ).filter( j -> j.appId() == appId ).orElseThrow( () -> new NotFoundException( "There is no such job" ) ) ;
    }

    private String excludedBy( App app, Ask ask ) {
        if( ask.follows() == null ) return null ;
        JobRow earlier = jobs.find( ask.follows() ).filter( j -> j.appId() == app.id() )
                             .orElseThrow( () -> new InvalidRequestException( "'follows' names a job that doesn't exist" ) ) ;
        return ask.notModel() ? earlier.model() : null ;
    }

    private static String pinned( SetupSet set, App app, Ask ask ) {
        if( !app.bounds().mayPin() ) throw new HubException( HttpStatus.FORBIDDEN, "This application may not name a model", null ) ;
        return set.getCentral().resolve( ask.model() ) ;
    }

    private static void checkRoot( SetupSet set, App app, Ask ask, String excluded, String pinned ) {
        if( pinned != null ) {
            Route route = routeOf( set, app, ask.root(), ask.needs() ) ;
            if( !route.models().containsKey( pinned ) ) {
                String why = Routes.whyUnusable( pinned, app.setup(), set.getCentral(), app.bounds(), app.setup().roots().get( ask.root() ) ) ;
                throw new InvalidRequestException( "'model' can't be used: " + ( why == null ? "it can't do " + workOf( ask.needs() ) : why ) ) ;
            }
            if( pinned.equals( excluded ) ) throw new InvalidRequestException( "'model' is the one that 'notModel' excludes" ) ;
            return ;
        }
        checkEntry( set, app, ask.root(), ask.needs() ) ;
    }

    private static Route routeOf( SetupSet set, App app, String root, Needs needs ) {
        return set.routeOf( app.id(), root, needs ).orElseThrow( () -> new NotFoundException( "There is no root '" + root + "'" ) ) ;
    }

    private static void checkEntry( SetupSet set, App app, String root, Needs needs ) {
        if( routeOf( set, app, root, needs ).entry().isEmpty() ) {
            throw new InvalidRequestException( "No model of the root '" + root + "' can be used for " + workOf( needs ) ) ;
        }
    }

    private static String workOf( Needs needs ) {
        return switch( needs ) {
            case TEXT -> "text" ;
            case IMAGES -> "images" ;
            case SPEECH -> "speech" ;
        } ;
    }

    private long store( NewJob row, Ask ask, Instant now ) {
        String request = mapper.writeValueAsString( ask.stored() ) ;
        return images.using( () -> tx.execute( s -> {
            try {
                long id = jobs.insert( row ) ;
                for( Map.Entry<String, ImageData> e : ask.images().entrySet() ) {
                    files.writeImage( e.getKey(), e.getValue().bytes() ) ;
                    jobs.addImage( id, e.getKey(), e.getValue().bytes().length, e.getValue().type(), now ) ;
                }
                String path = files.pathFor( row.appName(), id, now ) ;
                jobs.setTraffic( id, path, files.write( path, "request", request ) ) ;
                return id ;
            }
            catch( IOException e ) {
                guard.failed( e ) ;
                throw HubException.cantWork( "Nothing can be sent now, because the audit can't be stored" ) ;
            }
        } ) ) ;
    }

    private boolean answerFromCache( LiveJob job, long appId, String hash, Instant since ) {
        try {
            JobRow source = jobs.findCached( appId, hash, since ).orElse( null ) ;
            if( source == null ) return false ;
            JobView old = view( source ) ;
            JobView answer = new JobView( job.getId(), "DONE", old.text(), old.json(), old.model(), old.tier(), 0, true,
                                          new JobView.Tokens( 0, 0, 0, 0 ), BigDecimal.ZERO,
                                          Duration.between( job.getCreatedAt(), clock.instant() ).toMillis(), null, null ) ;
            long bytes = files.write( job.getPath(), "result", mapper.writeValueAsString( answer ) ) ;
            List<AttemptRow> attempts = jobs.attemptsOf( source.id() ) ;
            int in = attempts.stream().mapToInt( a -> a.tokensIn() == null ? 0 : a.tokensIn() ).sum() ;
            int out = attempts.stream().mapToInt( a -> a.tokensOut() == null ? 0 : a.tokensOut() ).sum() ;
            jobs.endFromCache( job.getId(), source.model(), source.tier(), in, out, bytes, clock.instant() ) ;
            scheduler.hasEnded( job, "DONE", source.model(), source.tier(), true, 0, BigDecimal.ZERO ) ;
            return true ;
        }
        catch( IOException | RuntimeException e ) {
            log.warn( "The cache can't be used for job {}: {}", job.getId(), e.toString() ) ;
            return false ;
        }
    }

    /** The same for the same question, whatever the order in which its fields came. */
    private String hash( Ask ask, String pinned, String excluded ) {
        ObjectNode key = mapper.createObjectNode() ;
        key.put( "root", ask.root() ) ;
        key.put( "model", pinned ) ;
        key.put( "not", excluded ) ;
        JsonNode schema = ask.schema() ;
        if( schema != null ) key.set( "schema", schema ) ;
        if( ask.recording() != null ) {
            key.put( "audio", ask.recording().hash() ) ;
            key.put( "hint", ask.recording().hint() ) ;
            key.put( "language", ask.recording().language() ) ;
        }
        var list = key.putArray( "messages" ) ;
        for( Message m : ask.messages() ) {
            ObjectNode n = list.addObject() ;
            n.put( "role", m.role().name() ) ;
            n.put( "text", m.text() ) ;
            var hashes = n.putArray( "images" ) ;
            m.images().forEach( i -> hashes.add( i.hash() ) ) ;
        }
        return TrafficFiles.hash( mapper.writeValueAsString( key ).getBytes( StandardCharsets.UTF_8 ) ) ;
    }

    private static String lower( String s ) { return s == null ? null : s.toLowerCase( Locale.ROOT ) ; }
}
