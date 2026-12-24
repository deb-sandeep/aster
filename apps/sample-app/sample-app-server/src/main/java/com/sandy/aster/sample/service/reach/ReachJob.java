package com.sandy.aster.sample.service.reach;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Connects to another machine on the network, which macOS can forbid to
 * programs that run in the background.
 */
@Component
public class ReachJob extends AsterJob {

    private static final int TIMEOUT_MS = 5000 ;

    private final String target ;

    public ReachJob( @Value( "${sample.reach-target:}" ) String target ) {
        this.target = target ;
    }

    @Override
    public String executeJob( JobContext ctx, JobState state ) throws IOException {
        int colon = target.lastIndexOf( ':' ) ;
        if( colon < 1 ) {
            throw new IllegalStateException( "sample.reach-target must be host:port" ) ;
        }
        String host = target.substring( 0, colon ) ;
        int port = Integer.parseInt( target.substring( colon + 1 ) ) ;

        long start = System.nanoTime() ;
        try( Socket socket = new Socket() ) {
            socket.connect( new InetSocketAddress( host, port ), TIMEOUT_MS ) ;
        }
        return "Reached " + target + " in " + ( System.nanoTime() - start ) / 1_000_000 + " ms" ;
    }
}
