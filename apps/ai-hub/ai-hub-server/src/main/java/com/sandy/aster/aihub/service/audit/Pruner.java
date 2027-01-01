package com.sandy.aster.aihub.service.audit;

import com.sandy.aster.aihub.dao.JobDao;
import com.sandy.aster.aihub.dao.JobDao.Filter;
import com.sandy.aster.aihub.dao.JobDao.JobRow;
import com.sandy.aster.aihub.dao.StorageDao;
import com.sandy.aster.aihub.dao.StorageDao.Size;
import com.sandy.aster.aihub.service.EventLog;
import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/** Deletes old traffic. Only when somebody asks for it. */
@Slf4j
@Service
@RequiredArgsConstructor
public class Pruner {

    private static final int BATCH = 200 ;
    // More than a page of jobs takes
    private static final Duration ANSWER_AFTER = Duration.ofSeconds( 10 ) ;

    /**
     * @param to   The last day
     * @param app  Null for all
     * @param rows Also the rows of the database, of which only totals stay
     */
    public record Request( LocalDate from, LocalDate to, String app, boolean rows ) {}

    /**
     * @param what    What is deleted, for people
     * @param problem Null if there was none
     */
    public record Progress( boolean active, String what, long total, long done, long freedBytes, Instant startedAt, String problem ) {}

    /** @param next The next jobs after an id, at most as many as the second parameter says */
    private record Work( String what, boolean rows, Size size, BiFunction<Long, Integer, List<JobRow>> next ) {}

    private final StorageDao dao ;
    private final JobDao jobs ;
    private final TrafficFiles files ;
    private final ImageLock images ;
    private final EventLog events ;
    private final TransactionTemplate tx ;
    private final Clock clock ;

    private volatile Progress progress ;
    private volatile boolean cancelled ;

    /** @return Null if nothing was pruned since the start */
    public Progress progress() { return progress ; }

    public Size preview( Request r ) {
        check( r ) ;
        return dao.prunable( start( r ), end( r ), r.app(), r.rows() ) ;
    }

    public synchronized void start( Request r, boolean wait ) {
        Size size = preview( r ) ;
        String app = r.app() == null ? "All applications" : r.app() ;
        String days = r.from() + " to " + r.to() ;
        Thread thread = start( r.rows() ? "PRUNED_WITH_ROWS" : "PRUNED_FILES", app, days + ", ",
                               new Work( app + ", " + days, r.rows(), size,
                                         ( after, count ) -> dao.nextToPrune( start( r ), end( r ), r.app(), r.rows(), after, count ) ) ) ;
        if( wait ) await( thread, null ) ;
    }

    /**
     * Deletes the jobs of a list with their rows, and waits a short time for the end.
     *
     * @param f Has ids, or the last id that was seen, so that nothing newer is deleted. Jobs that haven't ended stay
     */
    public synchronized Progress delete( Filter f ) {
        boolean isSelected = f.ids() != null && !f.ids().isEmpty() ;
        if( !isSelected && f.maxId() == null ) throw new InvalidRequestException( "Choose what to delete" ) ;
        Size size = jobs.endedSize( f ) ;
        if( size.count() == 0 ) throw new InvalidRequestException( "None of these jobs can be deleted" ) ;
        String what = isSelected ? "Jobs selected in the audit" : "Jobs found in the audit" ;
        String ids = isSelected ? f.ids().stream().map( String::valueOf ).collect( Collectors.joining( ", " ) ) + ": " : "" ;
        await( start( "JOBS_DELETED", what, ids, new Work( what, true, size, ( after, count ) -> jobs.nextEnded( f, after, count ) ) ), ANSWER_AFTER ) ;
        return progress ;
    }

    private Thread start( String action, String target, String detail, Work work ) {
        if( progress != null && progress.active() ) throw new ConflictException( "Jobs are being deleted already. Try again when that is done" ) ;
        events.record( action, target, detail + work.size().count() + " jobs, " + work.size().bytes() + " bytes" ) ;
        cancelled = false ;
        progress = new Progress( true, work.what(), work.size().count(), 0, 0, clock.instant(), null ) ;
        return Thread.ofVirtual().name( "pruner" ).start( () -> run( work ) ) ;
    }

    private static void await( Thread thread, Duration atMost ) {
        try {
            if( atMost == null ) thread.join() ;
            else thread.join( atMost ) ;
        }
        catch( InterruptedException e ) { Thread.currentThread().interrupt() ; }
    }

    public void cancel() { cancelled = true ; }

    private void run( Work w ) {
        String problem = null ;
        try {
            long after = 0 ;
            while( !cancelled ) {
                List<JobRow> batch = w.next().apply( after, BATCH ) ;
                if( batch.isEmpty() ) break ;
                for( JobRow job : batch ) {
                    prune( job, w.rows() ) ;
                    after = job.id() ;
                    if( cancelled ) break ;
                }
            }
            if( w.rows() ) tx.executeWithoutResult( s -> dao.compactTotals() ) ;
            removeImages() ;
            if( cancelled ) problem = "Cancelled" ;
        }
        catch( Exception e ) {
            log.error( "Pruning failed", e ) ;
            problem = "It failed: " + e.getMessage() ;
        }
        Progress p = progress ;
        progress = new Progress( false, w.what(), p.total(), p.done(), p.freedBytes(), p.startedAt(), problem ) ;
    }

    private void prune( JobRow job, boolean rows ) throws IOException {
        long freed = job.prunedAt() == null ? job.requestBytes() + job.replyBytes() : 0 ;
        // The mark first. If this is broken off, files are left over, but no row promises what is gone
        tx.executeWithoutResult( s -> {
            if( rows ) dao.removeRows( job.id(), clock.getZone().getRules().getOffset( job.createdAt() ).getTotalSeconds() ) ;
            else dao.markPruned( job.id(), clock.instant() ) ;
        } ) ;
        files.delete( job.trafficPath(), job.attempts() ) ;
        files.deleteEmptyFolders( job.trafficPath() ) ;
        add( 1, freed ) ;
    }

    private void removeImages() throws IOException {
        while( true ) {
            List<String> unused = dao.unusedImages() ;
            if( unused.isEmpty() ) return ;
            for( String hash : unused ) {
                long size = files.imageBytes( hash ) ;
                boolean gone = images.deleting( () -> {
                    if( !dao.removeImage( hash ) ) return false ;
                    files.deleteImageQuietly( hash ) ;
                    return true ;
                } ) ;
                if( gone ) add( 0, size ) ;
            }
        }
    }

    private void add( int jobs, long bytes ) {
        Progress p = progress ;
        progress = new Progress( true, p.what(), p.total(), p.done() + jobs, p.freedBytes() + bytes, p.startedAt(), null ) ;
    }

    private static void check( Request r ) {
        if( r == null || r.from() == null || r.to() == null || r.to().isBefore( r.from() ) ) throw new InvalidRequestException( "Choose a period" ) ;
    }

    private Instant start( Request r ) { return r.from().atStartOfDay( clock.getZone() ).toInstant() ; }

    private Instant end( Request r ) { return r.to().plusDays( 1 ).atStartOfDay( clock.getZone() ).toInstant() ; }
}
