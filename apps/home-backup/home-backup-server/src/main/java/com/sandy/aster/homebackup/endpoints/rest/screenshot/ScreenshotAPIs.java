package com.sandy.aster.homebackup.endpoints.rest.screenshot;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.homebackup.service.screenshot.ScreenshotArchive.Month;
import com.sandy.aster.homebackup.service.screenshot.ScreenshotService;
import com.sandy.aster.homebackup.service.screenshot.ScreenshotService.Summary;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;
import java.time.Duration;

@RestController
@RequestMapping( "/Screenshot" )
@RequiredArgsConstructor
public class ScreenshotAPIs {

    private final ScreenshotService screenshotService ;

    @GetMapping
    public ResponseEntity<AR<Summary>> getSummary() {
        return AR.success( screenshotService.getSummary() ) ;
    }

    @GetMapping( "/Month/{month}" )
    public ResponseEntity<AR<Month>> getMonth( @PathVariable String month ) {
        return AR.success( screenshotService.getMonth( month ) ) ;
    }

    @GetMapping( "/Image/{date}/{time}" )
    public ResponseEntity<Resource> getImage( @PathVariable String date, @PathVariable String time ) {
        Path file = screenshotService.getImage( date, time ) ;
        ContentDisposition name = ContentDisposition.inline().filename( file.getFileName().toString() ).build() ;
        // An image never changes. Private, since only users who are logged in may see it
        return ResponseEntity.ok()
                .contentType( MediaType.IMAGE_PNG )
                .cacheControl( CacheControl.maxAge( Duration.ofDays( 30 ) ).cachePrivate() )
                .header( HttpHeaders.CONTENT_DISPOSITION, name.toString() )
                .body( new FileSystemResource( file ) ) ;
    }
}
