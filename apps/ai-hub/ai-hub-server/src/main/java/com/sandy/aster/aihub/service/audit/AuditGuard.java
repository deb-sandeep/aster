package com.sandy.aster.aihub.service.audit;

import com.sandy.aster.aihub.dao.JobDao;
import com.sandy.aster.aihub.service.HubSettings;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** No storing, no sending. Knows whether the audit can be written, and looks again until it can. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditGuard {

    public static final long GB = 1_000_000_000L ;

    private final TrafficFiles files ;
    private final JobDao jobs ;
    private final HubSettings settings ;

    private final List<Runnable> listeners = new CopyOnWriteArrayList<>() ;
    // Null while all is well
    private volatile String problem ;

    /** @return Why nothing can be sent. Null if it can */
    public String problem() { return problem ; }

    public void onChange( Runnable listener ) { listeners.add( listener ) ; }

    public void failed( Exception e ) {
        log.error( "The audit can't be written, so nothing is sent", e ) ;
        set( "It can't be written: " + e.getClass().getSimpleName() ) ;
    }

    public void check() {
        try {
            long free = files.freeBytes() ;
            files.probe() ;
            jobs.find( 0 ) ;
            set( free < settings.getStopAtFreeGb() * GB
                 ? "Only " + free / GB + " GB are free. Sending needs " + settings.getStopAtFreeGb() + " GB" : null ) ;
        }
        catch( Exception e ) {
            if( problem == null ) log.error( "The audit can't be written", e ) ;
            set( "It can't be written: " + e.getClass().getSimpleName() ) ;
        }
    }

    private void set( String now ) {
        boolean changed = ( problem == null ) != ( now == null ) ;
        problem = now ;
        if( !changed ) return ;
        if( now == null ) log.info( "The audit can be written again" ) ;
        listeners.forEach( Runnable::run ) ;
    }
}
