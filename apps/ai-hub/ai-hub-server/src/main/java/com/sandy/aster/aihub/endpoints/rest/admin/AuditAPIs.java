package com.sandy.aster.aihub.endpoints.rest.admin;

import com.sandy.aster.aihub.dao.JobDao.Filter;
import com.sandy.aster.aihub.dao.JobDao.JobRow;
import com.sandy.aster.aihub.dao.StorageDao.Size;
import com.sandy.aster.aihub.service.audit.AuditService;
import com.sandy.aster.aihub.service.audit.AuditService.JobDetail;
import com.sandy.aster.aihub.service.audit.AuditService.Picture;
import com.sandy.aster.aihub.service.audit.Pruner;
import com.sandy.aster.aihub.service.audit.StorageService;
import com.sandy.aster.aihub.service.audit.StorageService.Overview;
import com.sandy.aster.aihub.service.usage.UsageService;
import com.sandy.aster.aihub.service.usage.UsageService.Report;
import com.sandy.aster.core.api.AR;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** The audit, its storage, and the reports made from it. */
@RestController
@RequiredArgsConstructor
public class AuditAPIs {

    private static final int MAX_ROWS = 500 ;

    private final AuditService audit ;
    private final StorageService storage ;
    private final Pruner pruner ;
    private final UsageService usage ;

    @GetMapping( "/Audit/Job" )
    public ResponseEntity<AR<List<JobRow>>> find( @RequestParam( required = false ) Long app, @RequestParam( required = false ) String root,
            @RequestParam( required = false ) String purpose, @RequestParam( required = false ) String ref,
            @RequestParam( required = false ) String model, @RequestParam( required = false ) String state,
            @RequestParam( required = false ) String tier, @RequestParam( required = false ) Instant from,
            @RequestParam( required = false ) Instant to, @RequestParam( required = false ) Long before,
            @RequestParam( defaultValue = "100" ) int count ) {
        return AR.success( audit.find( new Filter( app, root, purpose, ref, model, state, tier, from, to, before, Math.clamp( count, 1, MAX_ROWS ) ) ) ) ;
    }

    @GetMapping( "/Audit/Job/{id}" )
    public ResponseEntity<AR<JobDetail>> job( @PathVariable long id ) { return AR.success( audit.job( id ) ) ; }

    @GetMapping( "/Audit/Content/{id}" )
    public ResponseEntity<AR<Map<String, String>>> content( @PathVariable long id ) throws IOException { return AR.success( audit.content( id ) ) ; }

    @GetMapping( "/Audit/Content/{id}/Image/{hash}" )
    public ResponseEntity<byte[]> image( @PathVariable long id, @PathVariable String hash ) throws IOException {
        Picture p = audit.image( id, hash ) ;
        return ResponseEntity.ok().contentType( MediaType.parseMediaType( p.type() ) ).header( "X-Content-Type-Options", "nosniff" )
                             .cacheControl( CacheControl.noStore() ).body( p.bytes() ) ;
    }

    @GetMapping( "/Audit/Content/{id}/Zip" )
    public ResponseEntity<byte[]> zip( @PathVariable long id ) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream() ;
        audit.writeZip( id, out ) ;
        return ResponseEntity.ok().contentType( MediaType.valueOf( "application/zip" ) )
                             .header( HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"job-" + id + ".zip\"" ).body( out.toByteArray() ) ;
    }

    @GetMapping( "/Audit/Storage" )
    public ResponseEntity<AR<Overview>> storage() throws IOException { return AR.success( storage.overview() ) ; }

    @PostMapping( "/Prune/Preview" )
    public ResponseEntity<AR<Size>> preview( @RequestBody Pruner.Request req ) { return AR.success( pruner.preview( req ) ) ; }

    @PostMapping( "/Prune" )
    public ResponseEntity<AR<String>> prune( @RequestBody Pruner.Request req ) {
        pruner.start( req, false ) ;
        return AR.success() ;
    }

    @DeleteMapping( "/Prune" )
    public ResponseEntity<AR<String>> cancelPruning() {
        pruner.cancel() ;
        return AR.success() ;
    }

    @GetMapping( "/Usage/Report" )
    public ResponseEntity<AR<Report>> usage( @RequestParam LocalDate from, @RequestParam LocalDate to ) { return AR.success( usage.report( from, to ) ) ; }
}
