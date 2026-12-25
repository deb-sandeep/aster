package com.sandy.aster.gateway.endpoints.rest.admin.app.vo;

import com.sandy.aster.gateway.service.control.AppState;
import com.sandy.aster.gateway.service.control.AppStatus;
import com.sandy.aster.gateway.service.status.JobStatusReader.JobStatus;

import java.util.List;

/** Described at AppStatus. */
public record AppVO( String id, String name, String version, AppState state, String manifestProblem, boolean canControl,
                     Integer pid, Long uptimeSeconds, Integer memoryMb, AppStatus.Exit lastExit, List<JobStatus> jobs ) {

    public AppVO( AppStatus s, List<JobStatus> jobs ) {
        this( s.id(), s.name(), s.version(), s.state(), s.manifestProblem(), s.canControl(), s.pid(), s.uptimeSeconds(),
              s.memoryMb(), s.lastExit(), jobs ) ;
    }
}
