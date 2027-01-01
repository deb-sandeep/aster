package com.sandy.aster.aihub.service.audit;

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
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Deletes old traffic. Only when somebody asks for it. */
@Slf4j
@Service
@RequiredArgsConstructor
public class Pruner {

    private static final int BATCH = 200 ;

    /**
     * @param to   The last day
     * @param app  Null for all
     * @param rows Also the rows of the database, of which only totals stay
     */
    public record Request( LocalDate from, LocalDate to, String app, boolean rows ) {}

    /** @param problem Null if there was none */
    public record Progress( boolean active, Request request, long total, long done, long freedBytes, Instant startedAt, String problem ) {}

    private final StorageDao dao ;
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
        if( progress != null && progress.active() ) throw new ConflictException( "A pruning is running already" ) ;
        events.record( r.rows() ? "PRUNED_WITH_ROWS" : "PRUNED_FILES", r.app() == null ? "All applications" : r.app(),
                       r.from() + " to " + r.to() + ", " + size.count() + " jobs, " + size.bytes() + " bytes" ) ;
        cancelled = false ;
        progress = new Progress( true, r, size.count(), 0, 0, clock.instant(), null ) ;
        Thread thread = Thread.ofVirtual().name( "pruner" ).start( () -> run( r ) ) ;
        if( !wait ) return ;
        try { thread.join() ; }
        catch( InterruptedException e ) { Thread.currentThread().interrupt() ; }
    }

    public void cancel() { cancelled = true ; }

    private void run( Request r ) {
        String problem = null ;
        try {
            long after = 0 ;
            while( !cancelled ) {
                List<JobRow> batch = dao.nextToPrune( start( r ), end( r ), r.app(), r.rows(), after, BATCH ) ;
                if( batch.isEmpty() ) break ;
                for( JobRow job : batch ) {
                    prune( job, r.rows() ) ;
                    after = job.id() ;
                    if( cancelled ) break ;
                }
            }
            if( r.rows() ) tx.executeWithoutResult( s -> dao.compactTotals() ) ;
            removeImages() ;
            if( cancelled ) problem = "Cancelled" ;
        }
        catch( Exception e ) {
            log.error( "Pruning failed", e ) ;
            problem = "It failed: " + e.getMessage() ;
        }
        Progress p = progress ;
        progress = new Progress( false, r, p.total(), p.done(), p.freedBytes(), p.startedAt(), problem ) ;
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
        progress = new Progress( true, p.request(), p.total(), p.done() + jobs, p.freedBytes() + bytes, p.startedAt(), null ) ;
    }

    private static void check( Request r ) {
        if( r == null || r.from() == null || r.to() == null || r.to().isBefore( r.from() ) ) throw new InvalidRequestException( "Choose a period" ) ;
    }

    private Instant start( Request r ) { return r.from().atStartOfDay( clock.getZone() ).toInstant() ; }

    private Instant end( Request r ) { return r.to().plusDays( 1 ).atStartOfDay( clock.getZone() ).toInstant() ; }
}
