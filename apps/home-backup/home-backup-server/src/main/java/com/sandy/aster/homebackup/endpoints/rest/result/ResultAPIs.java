package com.sandy.aster.homebackup.endpoints.rest.result;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.homebackup.endpoints.rest.result.vo.ResultVO;
import com.sandy.aster.homebackup.endpoints.rest.result.vo.RunVO;
import com.sandy.aster.homebackup.service.result.ResultService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The same for every kind of backup. */
@RestController
@RequestMapping( "/Result" )
@RequiredArgsConstructor
public class ResultAPIs {

    private static final int MAX_COUNT = 500 ;

    private final ResultService resultService ;

    @GetMapping( "/{kind}" )
    public ResponseEntity<AR<List<ResultVO>>> getResults( @PathVariable String kind,
                                                          @RequestParam( defaultValue = "50" ) int count ) {
        int limit = Math.clamp( count, 1, MAX_COUNT ) ;
        return AR.success( resultService.newest( kind, limit ).stream().map( ResultVO::new ).toList() ) ;
    }

    /** The same results, grouped by run. */
    @GetMapping( "/{kind}/Run" )
    public ResponseEntity<AR<List<RunVO>>> getRuns( @PathVariable String kind,
                                                    @RequestParam( defaultValue = "14" ) int count ) {
        int limit = Math.clamp( count, 1, MAX_COUNT ) ;
        return AR.success( resultService.newestRuns( kind, limit ).stream().map( RunVO::new ).toList() ) ;
    }
}
