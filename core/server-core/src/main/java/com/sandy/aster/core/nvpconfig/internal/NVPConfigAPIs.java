package com.sandy.aster.core.nvpconfig.internal;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.nvpconfig.NVPCfg;
import com.sandy.aster.core.nvpconfig.NVPManager;
import com.sandy.aster.core.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Lets an application offer a settings page. */
@Slf4j
@RestController
@RequestMapping( "/NVPConfig" )
@RequiredArgsConstructor
public class NVPConfigAPIs {

    public record NVPValueReq( @NotNull String value ) {}

    private final NVPManager manager ;
    private final CurrentUser currentUser ;

    @GetMapping
    public ResponseEntity<AR<List<NVPCfg>>> getAll() {
        return AR.success( manager.getAll() ) ;
    }

    @GetMapping( "/{group}" )
    public ResponseEntity<AR<List<NVPCfg>>> getGroup( @PathVariable String group ) {
        return AR.success( manager.getGroup( group ) ) ;
    }

    @PutMapping( "/{group}/{name}" )
    public ResponseEntity<AR<NVPCfg>> setValue( @PathVariable String group,
                                                @PathVariable String name,
                                                @Valid @RequestBody NVPValueReq req ) {
        String user = currentUser.requireLogin().loginName() ;
        NVPCfg cfg = manager.setValue( group, name, req.value() ) ;
        log.info( "Setting {}.{} changed by {}", group, name, user ) ;
        return AR.success( cfg ) ;
    }
}
