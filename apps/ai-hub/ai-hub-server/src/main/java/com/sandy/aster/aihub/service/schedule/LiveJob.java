package com.sandy.aster.aihub.service.schedule;

import com.sandy.aster.aihub.service.setup.Needs;
import com.sandy.aster.aihub.dao.JobDao.JobRow;
import com.sandy.aster.aihub.service.ask.Due;
import com.sandy.aster.aihub.service.routing.FailureKind;
import com.sandy.aster.aihub.service.routing.Progress;
import com.sandy.aster.aihub.service.routing.Progress.Paid;

import lombok.Getter;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** A job that hasn't ended. Its content stays in the audit's files. Guarded by the scheduler's lock, except for what is final. */
public final class LiveJob {

    private static final long MAX_PAUSE = 30 ;

    record Step( String model, String outcome ) {}

    @Getter final long id ;
    final long appId ;
    final String appName ;
    final String root ;
    final String purpose ;
    final Due due ;
    @Getter final Instant createdAt ;
    @Getter final String path ;
    final Needs needs ;
    final String pinned ;
    final String excluded ;

    final CompletableFuture<Void> ended = new CompletableFuture<>() ;

    final Map<String, Integer> tries = new HashMap<>() ;
    final List<Step> steps = new ArrayList<>() ;
    String lastModel ;
    FailureKind lastKind ;
    String lastFailure ;
    int attempts ;
    Instant waitingSince ;
    // A server that just failed needs a moment. Null if it may go at once
    private Instant notBefore ;
    // Also read by the worker
    volatile boolean cancelled ;

    public LiveJob( JobRow row, Needs needs ) {
        this.id = row.id() ;
        this.appId = row.appId() ;
        this.appName = row.appName() ;
        this.root = row.root() ;
        this.purpose = row.purpose() ;
        this.due = Due.valueOf( row.due() ) ;
        this.createdAt = row.createdAt() ;
        this.waitingSince = row.createdAt() ;
        this.path = row.trafficPath() ;
        this.needs = needs ;
        this.pinned = row.pinnedModel() ;
        this.excluded = row.notModel() ;
        this.attempts = row.attempts() ;
    }

    /** Completed when the job has ended and is stored. Fails if the hub stops before. */
    public CompletableFuture<Void> whenEnded() { return ended.copy() ; }

    /** @param kind Null if the attempt was interrupted, which isn't the model's fault */
    void tried( String model, FailureKind kind, String failure ) {
        steps.add( new Step( model, kind == null ? "interrupted" : kind.name() ) ) ;
        if( kind == null ) return ;
        lastModel = model ;
        lastKind = kind ;
        lastFailure = failure ;
        // What was refused would be refused again
        if( kind == FailureKind.OTHER ) tries.put( model, Integer.MAX_VALUE ) ;
        else if( !kind.isHandedBack() ) tries.merge( model, 1, Integer::sum ) ;
    }

    /** Waits a little before the same server is asked again, and longer each time. */
    void pauseAfter( FailureKind kind, String model, Instant now ) {
        int failures = tries.getOrDefault( model, 0 ) ;
        notBefore = kind == FailureKind.SERVER_ERROR && failures > 0 ? now.plusSeconds( Math.min( MAX_PAUSE, 1L << Math.min( failures - 1, 10 ) ) ) : null ;
    }

    boolean isPaused( Instant now ) { return notBefore != null && notBefore.isAfter( now ) ; }

    Progress progress( Instant now, int payHoursBeforeMidnight ) {
        return new Progress( pinned, excluded, tries, lastModel, lastKind, paid( now, payHoursBeforeMidnight ) ) ;
    }

    private Paid paid( Instant now, int hours ) {
        return switch( due ) {
            case NOW -> Paid.YES ;
            case WHENEVER -> Paid.NEVER ;
            case TODAY -> {
                Instant midnight = createdAt.atZone( ZoneOffset.UTC ).toLocalDate().plusDays( 1 ).atStartOfDay( ZoneOffset.UTC ).toInstant() ;
                yield now.isBefore( midnight.minus( Duration.ofHours( hours ) ) ) ? Paid.NOT_YET : Paid.YES ;
            }
        } ;
    }
}
