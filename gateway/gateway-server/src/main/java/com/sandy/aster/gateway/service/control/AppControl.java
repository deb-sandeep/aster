package com.sandy.aster.gateway.service.control;

import java.util.Optional;

/** Runs the servers of applications, and the gateway's own. */
public interface AppControl {

    /**
     * @param isDisabled     Whether it stays stopped after a reboot
     * @param pid            Null if it isn't running
     * @param runs           Starts since it was last loaded, which grows after a crash
     * @param lastExit       How the process before this one ended. Null if there was none.
     * @param uptimeSeconds  Null if it isn't running, as is memoryMb
     */
    record Process( boolean isLoaded, boolean isDisabled, Integer pid, int runs, String lastExit,
                    Long uptimeSeconds, Integer memoryMb ) {}

    class ControlException extends RuntimeException {
        public ControlException( String message ) { super( message ) ; }
    }

    /** Empty if this machine doesn't run applications as services. */
    Optional<Process> read( String appId ) ;

    /** Returns when it is loaded, but not necessarily healthy. */
    void start( String appId ) ;

    /** Returns when the process has ended. */
    void stop( String appId ) ;

    void restart( String appId ) ;
}
