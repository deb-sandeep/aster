package com.sandy.aster.homebackup.endpoints.rest.overview;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.homebackup.service.overview.OverviewService;
import com.sandy.aster.homebackup.service.overview.OverviewService.KindOverview;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping( "/Overview" )
@RequiredArgsConstructor
public class OverviewAPIs {

    private final OverviewService overviewService ;

    @GetMapping
    public ResponseEntity<AR<List<KindOverview>>> getOverview() {
        return AR.success( overviewService.getOverview() ) ;
    }
}
