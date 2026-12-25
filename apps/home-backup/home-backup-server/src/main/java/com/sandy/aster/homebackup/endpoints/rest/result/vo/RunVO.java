package com.sandy.aster.homebackup.endpoints.rest.result.vo;

import com.sandy.aster.homebackup.service.result.ResultService.Run;

import java.time.Instant;
import java.util.List;

public record RunVO( Instant startedAt, Instant endedAt, boolean success, Long bytes, List<ResultVO> results ) {

    public RunVO( Run run ) {
        this( run.startedAt(), run.endedAt(), run.isSuccess(), run.bytes(),
              run.results().stream().map( ResultVO::new ).toList() ) ;
    }
}
