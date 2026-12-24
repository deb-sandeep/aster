package com.sandy.aster.sample.endpoints.rest.control;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.sample.service.note.TidyJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping( "/Control" )
@RequiredArgsConstructor
public class ControlAPIs {

    private final TidyJob tidyJob ;
    private final CurrentUser currentUser ;

    /**
     * app.json already asks for this role. The check here shows how to do it
     * in code, for rules that depend on data.
     */
    @PostMapping( "/Tidy/FailNext" )
    public ResponseEntity<AR<String>> failNextTidy() {
        String user = currentUser.requireRole( "operator" ).loginName() ;
        tidyJob.failNext() ;
        log.info( "The next tidy run will fail, asked by {}", user ) ;
        return AR.success() ;
    }
}
