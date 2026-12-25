package com.sandy.aster.homebackup.endpoints.rest.database;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.homebackup.service.database.DatabaseService;
import com.sandy.aster.homebackup.service.database.DatabaseService.Databases;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping( "/Database" )
@RequiredArgsConstructor
public class DatabaseAPIs {

    private final DatabaseService databaseService ;

    @GetMapping
    public ResponseEntity<AR<Databases>> getDatabases() {
        return AR.success( databaseService.getDatabases() ) ;
    }
}
