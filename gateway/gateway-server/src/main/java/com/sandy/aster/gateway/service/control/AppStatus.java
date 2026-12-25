package com.sandy.aster.gateway.service.control;

import java.time.Instant;

/**
 * An application, or the gateway, as it is now.
 *
 * @param version         Null if it never had a valid manifest
 * @param state           Null if it has no server
 * @param manifestProblem Why its current release was refused. Null if it wasn't.
 * @param canControl      Whether it can be started and stopped here
 * @param pid             Null if it isn't running, or that isn't known
 */
public record AppStatus( String id, String name, String version, AppState state, String manifestProblem,
                         boolean canControl, Integer pid, Long uptimeSeconds, Integer memoryMb, Exit lastExit ) {

    /** @param at Null if the gateway didn't see it */
    public record Exit( String reason, Instant at ) {}
}
