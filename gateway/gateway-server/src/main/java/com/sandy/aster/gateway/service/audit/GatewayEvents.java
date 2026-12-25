package com.sandy.aster.gateway.service.audit;

import com.sandy.aster.gateway.service.control.AppSupervisor;
import com.sandy.aster.gateway.service.registry.RegistryEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Records what happens without a user. */
@Component
@RequiredArgsConstructor
public class GatewayEvents {

    private final AuditService audit ;
    private final AppSupervisor supervisor ;

    @EventListener( ApplicationReadyEvent.class )
    public void started() {
        audit.recordEvent( "STARTED", "gateway", AuditService.OK, supervisor.gatewayVersion() ) ;
    }

    @EventListener
    public void registryChanged( RegistryEvent e ) {
        switch( e.kind() ) {
            case VERSION -> audit.recordEvent( "NEW_VERSION", e.appId(), AuditService.OK, e.detail() ) ;
            case REMOVED -> audit.recordEvent( "REMOVED", e.appId(), AuditService.OK, null ) ;
            case REFUSED -> audit.recordEvent( "NEW_VERSION", e.appId(), AuditService.REFUSED, e.detail() ) ;
        }
    }
}
