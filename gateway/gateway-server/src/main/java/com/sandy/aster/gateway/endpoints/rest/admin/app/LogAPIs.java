package com.sandy.aster.gateway.endpoints.rest.admin.app;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.service.log.LogService;
import com.sandy.aster.gateway.service.log.LogService.LogFile;
import com.sandy.aster.gateway.service.log.LogService.LogPart;
import com.sandy.aster.gateway.service.log.LogService.SearchResult;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The logs of one application. For admins only: see GatewayApiInterceptor. */
@RestController
@RequestMapping( "/Admin/App/{id}/Log" )
@RequiredArgsConstructor
public class LogAPIs {

    private final LogService logs ;

    @GetMapping
    public ResponseEntity<AR<List<LogFile>>> getFiles( @PathVariable String id ) {
        return AR.success( logs.getFiles( id ) ) ;
    }

    /**
     * The end of a file, what comes before a position, or what was added after one.
     *
     * @param key Comes with every part, and is needed with 'after'
     */
    @GetMapping( "/{file}" )
    public ResponseEntity<AR<LogPart>> read( @PathVariable String id, @PathVariable String file,
                                             @RequestParam( required = false ) Long before,
                                             @RequestParam( required = false ) Long after,
                                             @RequestParam( required = false ) String key,
                                             @RequestParam( required = false ) String level ) {
        return AR.success( after != null ? logs.readAfter( id, file, after, key, level )
                                         : logs.readBefore( id, file, before, level ) ) ;
    }

    @GetMapping( "/Search" )
    public ResponseEntity<AR<SearchResult>> search( @PathVariable String id, @RequestParam String text,
                                                    @RequestParam( required = false ) String file,
                                                    @RequestParam( required = false ) String level ) {
        return AR.success( logs.search( id, text, file, level ) ) ;
    }

    @GetMapping( "/{file}/Download" )
    public ResponseEntity<Resource> download( @PathVariable String id, @PathVariable String file ) {
        String name = id + "-" + file.replaceFirst( "\\.gz$", "" ) ;
        return ResponseEntity.ok()
                .contentType( MediaType.TEXT_PLAIN )
                .header( HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename( name ).build().toString() )
                .header( "X-Content-Type-Options", "nosniff" )
                .body( new InputStreamResource( logs.download( id, file ) ) ) ;
    }

    @DeleteMapping
    public ResponseEntity<AR<String>> clean( @PathVariable String id ) {
        logs.clean( id ) ;
        return AR.success() ;
    }
}
