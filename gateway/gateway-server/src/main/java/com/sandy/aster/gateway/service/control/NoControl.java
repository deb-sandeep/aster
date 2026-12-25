package com.sandy.aster.gateway.service.control;

import java.util.Optional;

/** For development, where servers are started from the IDE. */
public class NoControl implements AppControl {

    @Override
    public Optional<Process> read( String appId ) {
        return Optional.empty() ;
    }

    @Override
    public void start( String appId ) { refuse() ; }

    @Override
    public void stop( String appId ) { refuse() ; }

    @Override
    public void restart( String appId ) { refuse() ; }

    private void refuse() {
        throw new ControlException( "Applications can't be controlled on this machine" ) ;
    }
}
