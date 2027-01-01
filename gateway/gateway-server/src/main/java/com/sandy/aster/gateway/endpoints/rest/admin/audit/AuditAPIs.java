package com.sandy.aster.gateway.endpoints.rest.admin.audit;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.endpoints.rest.admin.audit.vo.AuditPageVO;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.audit.AuditService.AuditFilter;
import com.sandy.aster.gateway.service.audit.AuditService.AuditSort;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** History. For admins only: see GatewayApiInterceptor. */
@RestController
@RequestMapping( "/Admin/Audit" )
@RequiredArgsConstructor
public class AuditAPIs {

    private final AuditService audit ;

    @GetMapping
    public ResponseEntity<AR<AuditPageVO>> search( AuditFilter filter,
                                                   @RequestParam( required = false ) AuditSort sort,
                                                   @RequestParam( defaultValue = "false" ) boolean descending,
                                                   @RequestParam( defaultValue = "0" ) int page,
                                                   @RequestParam( defaultValue = "50" ) int size ) {
        return AR.success( new AuditPageVO( audit.search( filter, sort, descending, page, size ) ) ) ;
    }

    /** Those that occur, to filter by. */
    @GetMapping( "/Action" )
    public ResponseEntity<AR<List<String>>> getActions() {
        return AR.success( audit.getActions() ) ;
    }
}
