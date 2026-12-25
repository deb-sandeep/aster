package com.sandy.aster.homebackup.endpoints.rest.database;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.homebackup.endpoints.rest.result.vo.RunVO;
import com.sandy.aster.homebackup.service.database.DatabaseService;
import com.sandy.aster.homebackup.service.database.DatabaseService.Databases;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping( "/Database" )
@RequiredArgsConstructor
public class DatabaseAPIs {

    private final DatabaseService databaseService ;

    @GetMapping
    public ResponseEntity<AR<Databases>> getDatabases() {
        return AR.success( databaseService.getDatabases() ) ;
    }

    /** Only runs of days that still have a restore point, and recent failures. */
    @GetMapping( "/Run" )
    public ResponseEntity<AR<List<RunVO>>> getRuns() {
        return AR.success( databaseService.getRuns().stream().map( RunVO::new ).toList() ) ;
    }
}
