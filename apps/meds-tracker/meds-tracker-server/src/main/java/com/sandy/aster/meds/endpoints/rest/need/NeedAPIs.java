package com.sandy.aster.meds.endpoints.rest.need;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.meds.endpoints.rest.need.vo.MonthlyNeedVO;
import com.sandy.aster.meds.service.need.NeedService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping( "/Need" )
@RequiredArgsConstructor
public class NeedAPIs {

    private final NeedService needService ;

    @GetMapping
    public ResponseEntity<AR<List<MonthlyNeedVO>>> getMonthlyNeeds() {
        return AR.success( needService.getMonthlyNeeds().stream().map( MonthlyNeedVO::new ).toList() ) ;
    }
}
