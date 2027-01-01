package com.sandy.aster.gateway.endpoints.rest.admin.mail;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.endpoints.rest.admin.mail.vo.MailDetailVO;
import com.sandy.aster.gateway.endpoints.rest.admin.mail.vo.MailKeyVO;
import com.sandy.aster.gateway.endpoints.rest.admin.mail.vo.MailPageVO;
import com.sandy.aster.gateway.endpoints.rest.admin.mail.vo.MailSettingsVO;
import com.sandy.aster.gateway.endpoints.rest.admin.mail.vo.reqres.CreateKeyReq;
import com.sandy.aster.gateway.endpoints.rest.admin.mail.vo.reqres.MailIdsReq;
import com.sandy.aster.gateway.service.mail.MailDispatcher;
import com.sandy.aster.gateway.service.mail.MailKeyService;
import com.sandy.aster.gateway.service.mail.MailKeyService.NewKey;
import com.sandy.aster.gateway.service.mail.MailService;
import com.sandy.aster.gateway.service.mail.MailService.Download;
import com.sandy.aster.gateway.service.mail.MailService.MailFileInfo;
import com.sandy.aster.gateway.service.mail.MailService.MailFilter;
import com.sandy.aster.gateway.service.mail.MailService.MailSort;
import com.sandy.aster.gateway.service.mail.MailSettingsService;
import com.sandy.aster.gateway.service.mail.MailTransport;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/** Mails, their settings and keys. For admins only: see GatewayApiInterceptor. */
@RestController
@RequestMapping( "/Admin/Mail" )
@RequiredArgsConstructor
public class MailAdminAPIs {

    private static final MediaType EML = MediaType.parseMediaType( "message/rfc822" ) ;
    private static final MediaType ZIP = MediaType.parseMediaType( "application/zip" ) ;
    // A mail can contain anything. No scripts or forms, and nothing from the internet, which would tell its sender
    private static final String ONLY_LOOK =
            "sandbox allow-popups; default-src 'none'; img-src data:; style-src 'unsafe-inline'; frame-ancestors 'self'" ;

    private final MailService mails ;
    private final MailDispatcher dispatcher ;
    private final MailSettingsService settings ;
    private final MailKeyService keys ;
    private final MailTransport transport ;

    // ---------------- Mails --------------------------------------------------

    @GetMapping
    public ResponseEntity<AR<MailPageVO>> search( MailFilter filter,
                                                  @RequestParam( required = false ) MailSort sort,
                                                  @RequestParam( defaultValue = "false" ) boolean descending,
                                                  @RequestParam( defaultValue = "0" ) int page,
                                                  @RequestParam( defaultValue = "50" ) int size ) {
        return AR.success( new MailPageVO( mails.search( filter, sort, descending, page, size ), mails.getSenders(),
                                           settings.getReady().isPresent(), transport.isReal() ) ) ;
    }

    @GetMapping( "/{id:\\d+}" )
    public ResponseEntity<AR<MailDetailVO>> get( @PathVariable long id ) {
        return AR.success( new MailDetailVO( mails.get( id ) ) ) ;
    }

    @GetMapping( "/{id:\\d+}/Html" )
    public ResponseEntity<String> getHtml( @PathVariable long id ) {
        return ResponseEntity.ok()
                .contentType( new MediaType( MediaType.TEXT_HTML, StandardCharsets.UTF_8 ) )
                .header( "Content-Security-Policy", ONLY_LOOK )
                .header( "X-Content-Type-Options", "nosniff" )
                .cacheControl( CacheControl.noStore() )
                .body( mails.getHtml( id ) ) ;
    }

    @GetMapping( "/{id:\\d+}/Attachment/{number}" )
    public ResponseEntity<byte[]> getAttachment( @PathVariable long id, @PathVariable int number ) {
        Download file = mails.getAttachment( id, number ) ;
        return download( file.name(), MediaType.parseMediaType( file.contentType() ) ).body( file.content() ) ;
    }

    /** One as it is, several in a ZIP. */
    @GetMapping( "/Download" )
    public ResponseEntity<StreamingResponseBody> download( @RequestParam List<Long> ids ) {
        List<MailFileInfo> files = mails.getFiles( ids ) ;
        if( ids.size() == 1 ) {
            return download( files.getFirst().name(), EML ).body( out -> Files.copy( files.getFirst().file(), out ) ) ;
        }
        return download( "mails.zip", ZIP ).body( out -> mails.writeZip( files, out ) ) ;
    }

    private ResponseEntity.BodyBuilder download( String name, MediaType type ) {
        return ResponseEntity.ok()
                .contentType( type )
                .header( "X-Content-Type-Options", "nosniff" )
                .cacheControl( CacheControl.noStore() )
                .header( HttpHeaders.CONTENT_DISPOSITION,
                         ContentDisposition.attachment().filename( name, StandardCharsets.UTF_8 ).build().toString() ) ;
    }

    @PostMapping( "/Resend" )
    public ResponseEntity<AR<String>> resend( @Valid @RequestBody MailIdsReq req ) {
        mails.resend( req.ids() ) ;
        return AR.success() ;
    }

    @PostMapping( "/Delete" )
    public ResponseEntity<AR<String>> delete( @Valid @RequestBody MailIdsReq req ) {
        mails.delete( req.ids() ) ;
        return AR.success() ;
    }

    // ---------------- Settings -----------------------------------------------

    @GetMapping( "/Settings" )
    public ResponseEntity<AR<MailSettingsVO>> getSettings() {
        return AR.success( new MailSettingsVO( settings.get() ) ) ;
    }

    @PutMapping( "/Settings" )
    public ResponseEntity<AR<MailSettingsVO>> changeSettings( @RequestBody MailSettingsVO req ) {
        settings.change( req.toSettings() ) ;
        dispatcher.retryNow() ;
        return AR.success( new MailSettingsVO( settings.get() ) ) ;
    }

    /** Whether a mail really went out: not in development. */
    @PostMapping( "/Settings/Test" )
    public ResponseEntity<AR<Boolean>> testSettings( @RequestBody MailSettingsVO req ) {
        dispatcher.sendTest( req.toSettings() ) ;
        return AR.success( transport.isReal() ) ;
    }

    // ---------------- Keys ---------------------------------------------------

    @GetMapping( "/Key" )
    public ResponseEntity<AR<List<MailKeyVO>>> getKeys() {
        return AR.success( keys.getAll().stream().map( MailKeyVO::new ).toList() ) ;
    }

    @PostMapping( "/Key" )
    public ResponseEntity<AR<NewKey>> createKey( @RequestBody CreateKeyReq req ) {
        return AR.success( keys.create( req.name() ) ) ;
    }

    @DeleteMapping( "/Key/{id}" )
    public ResponseEntity<AR<String>> revokeKey( @PathVariable long id ) {
        keys.revoke( id ) ;
        return AR.success() ;
    }
}
