package com.sandy.aster.homebackup.endpoints.rest.result.vo;

import com.sandy.aster.homebackup.dao.result.BackupResult;

import java.time.Instant;

public record ResultVO( long id, String item, Instant startedAt, Instant endedAt, boolean success,
                        Long bytes, Integer files, String message ) {

    public ResultVO( BackupResult r ) {
        this( r.getId(), r.getItem(), r.getStartedAt(), r.getEndedAt(), r.isSuccess(),
              r.getBytes(), r.getFiles(), r.getMessage() ) ;
    }
}
