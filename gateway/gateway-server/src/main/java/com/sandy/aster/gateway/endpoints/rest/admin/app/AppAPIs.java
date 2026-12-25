package com.sandy.aster.gateway.endpoints.rest.admin.app;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.endpoints.rest.admin.app.vo.AppVO;
import com.sandy.aster.gateway.service.control.AppStatus;
import com.sandy.aster.gateway.service.control.AppSupervisor;
import com.sandy.aster.gateway.service.control.AppSupervisor.Action;
import com.sandy.aster.gateway.service.status.JobStatusReader;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Applications and their servers. For admins only: see GatewayApiInterceptor. */
@RestController
@RequestMapping( "/Admin/App" )
@RequiredArgsConstructor
public class AppAPIs {

    private final AppSupervisor supervisor ;
    private final JobStatusReader jobs ;

    @GetMapping
    public ResponseEntity<AR<List<AppVO>>> getApps() {
        return AR.success( supervisor.getAll().stream().map( this::toVO ).toList() ) ;
    }

    @GetMapping( "/{id}" )
    public ResponseEntity<AR<AppVO>> getApp( @PathVariable String id ) {
        return AR.success( toVO( supervisor.get( id ) ) ) ;
    }

    @PostMapping( "/{id}/Start" )
    public ResponseEntity<AR<AppVO>> start( @PathVariable String id ) {
        return begin( id, Action.START ) ;
    }

    @PostMapping( "/{id}/Stop" )
    public ResponseEntity<AR<AppVO>> stop( @PathVariable String id ) {
        return begin( id, Action.STOP ) ;
    }

    @PostMapping( "/{id}/Restart" )
    public ResponseEntity<AR<AppVO>> restart( @PathVariable String id ) {
        return begin( id, Action.RESTART ) ;
    }

    // The answer comes before it is done, and tells the state on the way
    private ResponseEntity<AR<AppVO>> begin( String id, Action action ) {
        supervisor.begin( id, action ) ;
        return ResponseEntity.status( HttpStatus.ACCEPTED ).body( getApp( id ).getBody() ) ;
    }

    private AppVO toVO( AppStatus status ) {
        return new AppVO( status, jobs.read( status.id() ) ) ;
    }
}
