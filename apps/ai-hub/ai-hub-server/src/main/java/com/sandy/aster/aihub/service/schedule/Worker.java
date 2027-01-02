package com.sandy.aster.aihub.service.schedule;

import com.sandy.aster.aihub.service.provider.Recording;
import com.sandy.aster.aihub.service.setup.Needs;
import com.sandy.aster.aihub.dao.JobDao;
import com.sandy.aster.aihub.dao.JobDao.AttemptEnd;
import com.sandy.aster.aihub.dao.JobDao.AttemptRow;
import com.sandy.aster.aihub.dao.JobDao.JobRow;
import com.sandy.aster.aihub.dao.JobDao.NewAttempt;
import com.sandy.aster.aihub.service.ask.AskReader;
import com.sandy.aster.aihub.service.ask.JobView;
import com.sandy.aster.aihub.service.ask.ReplyCheck;
import com.sandy.aster.aihub.service.ask.ReplyCheck.Checked;
import com.sandy.aster.aihub.service.audit.AuditGuard;
import com.sandy.aster.aihub.service.audit.TrafficFiles;
import com.sandy.aster.aihub.service.provider.Answer;
import com.sandy.aster.aihub.service.provider.CallFailedException;
import com.sandy.aster.aihub.service.provider.ModelCall;
import com.sandy.aster.aihub.service.provider.ModelClient;
import com.sandy.aster.aihub.service.provider.RawReply;
import com.sandy.aster.aihub.service.setup.CentralSetup.Price;
import com.sandy.aster.aihub.service.setup.Tier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.sandy.aster.aihub.service.setup.Tier.*;

/** Does the slow part of an attempt on a thread of its own: stores, sends, and stores again. */
@Slf4j
@Component
@RequiredArgsConstructor
class Worker {

    private static final Duration AGAIN = Duration.ofSeconds( 5 ) ;
    private static final BigDecimal MILLION = BigDecimal.valueOf( 1_000_000 ) ;
    // They can name the account
    private static final Set<String> PRIVATE_HEADERS = Set.of( "set-cookie", "authorization" ) ;

    interface Finished { boolean tell( Assignment a, Outcome outcome ) ; }

    interface Ended {
        void tell( LiveJob job, String state, String model, String tier, boolean fromCache, Integer tokens, BigDecimal cost ) ;
    }

    private interface Storing { void run() throws Exception ; }

    private final JobDao jobs ;
    private final TrafficFiles files ;
    private final AuditGuard guard ;
    private final AskReader reader ;
    private final ReplyCheck replyCheck ;
    private final ModelClient client ;
    private final ObjectMapper mapper ;
    private final TransactionTemplate tx ;
    private final Clock clock ;

    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor() ;

    void begin( Assignment a, Finished finished, Ended ended ) { threads.execute( () -> attempt( a, finished, ended ) ) ; }

    void stop() { threads.shutdownNow() ; }

    Needs needsOf( JobRow row ) {
        try {
            String request = files.read( row.trafficPath(), "request" ) ;
            return reader.hasRecording( mapper.readTree( request ) ) ? Needs.SPEECH : request.contains( "\"sha256:" ) ? Needs.IMAGES : Needs.TEXT ;
        }
        catch( Exception e ) {
            return Needs.TEXT ;
        }
    }

    private void attempt( Assignment a, Finished finished, Ended ended ) {
        try {
            ModelCall call ;
            try {
                call = prepare( a ) ;
            }
            catch( Exception e ) {
                if( Thread.currentThread().isInterrupted() ) return ;
                // Nothing was sent, and nothing will be until this works again
                guard.failed( e ) ;
                finished.tell( a, null ) ;
                return ;
            }
            Outcome outcome = send( a, call ) ;
            if( finished.tell( a, outcome ) ) {
                if( a.job.cancelled && outcome.failure() != null ) end( a.job, "CANCELLED", null, null, ended ) ;
                else succeed( a, outcome, ended ) ;
            }
        }
        catch( InterruptedException e ) {
            // The hub stops. The next start finds the attempt, and tries the job again
            Thread.currentThread().interrupt() ;
        }
        catch( RuntimeException e ) {
            log.error( "An attempt of job {} failed in the hub", a.job.id, e ) ;
        }
    }

    /** Stores the attempt, and what it will send. */
    private ModelCall prepare( Assignment a ) throws Exception {
        JsonNode request = mapper.readTree( files.read( a.job.path, "request" ) ) ;
        JsonNode schema = request.hasNonNull( "schema" ) ? request.get( "schema" ) : null ;
        Recording recording = reader.hasRecording( request ) ? reader.readStoredRecording( request ) : null ;
        ModelCall call = new ModelCall( a.gateway, a.apiKey, a.definition, a.modelId(), a.use,
                                        recording == null ? reader.readStored( request ) : List.of(), schema, recording ) ;
        long bytes = files.write( a.job.path, "a" + a.number + ".sent", client.describe( call ) ) ;
        tx.executeWithoutResult( s -> {
            jobs.insertAttempt( new NewAttempt( a.job.id, a.job.appId, a.number, a.model, a.modelId(), a.definition.gateway(), a.tier.name(),
                                                a.reason, a.startedAt ) ) ;
            jobs.setState( a.job.id, "RUNNING", a.startedAt ) ;
            jobs.addBytes( a.job.id, bytes, 0 ) ;
        } ) ;
        return call ;
    }

    private Outcome send( Assignment a, ModelCall call ) throws InterruptedException {
        long begin = System.nanoTime() ;
        RawReply raw = null ;
        Answer answer = null ;
        JsonNode json = null ;
        CallFailedException failure = null ;
        try {
            CompletableFuture<HttpResponse<String>> exchange = client.start( call ) ;
            a.exchange = exchange ;
            // Cancelled just before it began
            if( a.job.cancelled || a.terminated ) exchange.cancel( true ) ;
            raw = client.await( call, exchange ) ;
            answer = client.read( call, raw ) ;
            if( call.schema() != null ) {
                Checked checked = replyCheck.check( call.schema(), answer.text() ) ;
                json = checked.json() ;
                if( checked.problem() != null ) failure = client.badReply( checked.problem(), answer.usage() ) ;
            }
        }
        catch( CallFailedException e ) {
            failure = e ;
        }
        catch( RuntimeException e ) {
            log.error( "Job {} can't be sent to {}", a.job.id, a.model, e ) ;
            failure = client.hubError() ;
        }
        long elapsed = ( System.nanoTime() - begin ) / 1_000_000 ;
        Answer.Usage usage = failure != null ? failure.getUsage() : answer.usage() ;
        BigDecimal cost = usage == null ? null : usage.cost() != null ? usage.cost() : estimate( a, usage ) ;
        String source = usage == null || a.tier == LOCAL ? null : usage.cost() != null ? "REPORTED" : "ESTIMATED" ;
        Outcome outcome = new Outcome( answer, json, failure, usage, cost, source, elapsed ) ;
        store( a, raw, outcome ) ;
        return outcome ;
    }

    private static BigDecimal estimate( Assignment a, Answer.Usage usage ) {
        Price price = a.definition.price() ;
        if( a.tier != Tier.PAID || price == null || price.input() == null || price.output() == null ) return BigDecimal.ZERO ;
        return price.input().multiply( BigDecimal.valueOf( usage.in() ) ).add( price.output().multiply( BigDecimal.valueOf( usage.out() ) ) )
                    .divide( MILLION, 6, RoundingMode.HALF_UP ) ;
    }

    private void store( Assignment a, RawReply raw, Outcome o ) throws InterruptedException {
        boolean good = o.failure() == null ;
        String outcome = good ? "OK" : a.job.cancelled ? "CANCELLED" : "FAILED" ;
        ObjectNode received = mapper.createObjectNode() ;
        if( raw == null ) received.put( "error", o.failure().getMessage() ) ;
        else {
            received.put( "status", raw.status() ) ;
            TreeMap<String, List<String>> headers = new TreeMap<>( raw.headers() ) ;
            headers.keySet().removeIf( h -> PRIVATE_HEADERS.contains( h.toLowerCase( Locale.ROOT ) ) ) ;
            received.set( "headers", mapper.valueToTree( headers ) ) ;
            // As text, so that it stays as it came, whatever it is
            received.put( "body", raw.body() ) ;
        }
        Answer.Usage u = o.usage() ;
        untilStored( () -> {
            long bytes = files.write( a.job.path, "a" + a.number + ".received", mapper.writeValueAsString( received ) ) ;
            tx.executeWithoutResult( s -> {
                jobs.endAttempt( a.job.id, a.number, new AttemptEnd( outcome, good ? null : o.failure().getKind().name(),
                        good ? null : o.failure().getMessage(), o.elapsedMs(), u == null ? null : u.in(), u == null ? null : u.cached(),
                        u == null ? null : u.out(), u == null ? null : u.reasoning(), o.cost(), o.costSource(), u == null ? null : u.audioMs() ) ) ;
                jobs.addBytes( a.job.id, 0, bytes ) ;
                if( !good ) jobs.setState( a.job.id, "WAITING", null ) ;
            } ) ;
        } ) ;
    }

    private void succeed( Assignment a, Outcome o, Ended ended ) throws InterruptedException {
        List<AttemptRow> all = attemptsOf( a.job ) ;
        JobView view = view( a.job, "DONE", o.answer().text(), o.json(), a.model, a.tier.name().toLowerCase( Locale.ROOT ), all, null ) ;
        untilStored( () -> {
            long bytes = files.write( a.job.path, "result", mapper.writeValueAsString( view ) ) ;
            jobs.end( a.job.id, "DONE", a.model, a.tier.name(), null, null, bytes, clock.instant() ) ;
        } ) ;
        ended.tell( a.job, "DONE", a.model, a.tier.name(), false, tokens( view ), view.cost() ) ;
    }

    /** Ends a job without an answer. */
    void end( LiveJob job, String state, String kind, String reason, Ended ended ) {
        threads.execute( () -> {
            try {
                List<AttemptRow> all = attemptsOf( job ) ;
                JobView.Failure failure = kind == null ? null : new JobView.Failure( kind, reason ) ;
                JobView view = view( job, state, null, null, null, null, all, failure ) ;
                AttemptRow last = all.isEmpty() ? null : all.getLast() ;
                untilStored( () -> {
                    long bytes = files.write( job.path, "result", mapper.writeValueAsString( view ) ) ;
                    jobs.end( job.id, state, last == null ? null : last.model(), last == null ? null : last.tier(), kind, reason, bytes, clock.instant() ) ;
                } ) ;
                ended.tell( job, state, last == null ? null : last.model(), last == null ? null : last.tier(), false, tokens( view ), view.cost() ) ;
            }
            catch( InterruptedException e ) {
                Thread.currentThread().interrupt() ;
            }
        } ) ;
    }

    private List<AttemptRow> attemptsOf( LiveJob job ) throws InterruptedException {
        List<List<AttemptRow>> found = new ArrayList<>() ;
        untilStored( () -> found.add( jobs.attemptsOf( job.id ) ) ) ;
        return found.getFirst() ;
    }

    private JobView view( LiveJob job, String state, String text, JsonNode json, String model, String tier, List<AttemptRow> all,
                          JobView.Failure failure ) {
        int in = 0, cached = 0, out = 0, reasoning = 0 ;
        BigDecimal cost = BigDecimal.ZERO ;
        for( AttemptRow r : all ) {
            in += orZero( r.tokensIn() ) ;
            cached += orZero( r.tokensCached() ) ;
            out += orZero( r.tokensOut() ) ;
            reasoning += orZero( r.tokensReasoning() ) ;
            if( r.cost() != null ) cost = cost.add( r.cost() ) ;
        }
        return new JobView( job.id, state, text, json, model, tier, all.size(), false, new JobView.Tokens( in, cached, out, reasoning ),
                            cost.signum() == 0 ? BigDecimal.ZERO : cost.stripTrailingZeros(),
                            Duration.between( job.createdAt, clock.instant() ).toMillis(), failure, null ) ;
    }

    private static int orZero( Integer n ) { return n == null ? 0 : n ; }

    private static Integer tokens( JobView v ) { return v.tokens().in() + v.tokens().out() ; }

    /** An answer is never thrown away because the disk is full. It waits here until it can be stored. */
    private void untilStored( Storing storing ) throws InterruptedException {
        while( true ) {
            try {
                storing.run() ;
                return ;
            }
            catch( InterruptedException e ) {
                throw e ;
            }
            catch( Exception e ) {
                if( Thread.currentThread().isInterrupted() ) throw new InterruptedException() ;
                guard.failed( e ) ;
                Thread.sleep( AGAIN ) ;
            }
        }
    }
}
