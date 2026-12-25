package com.sandy.aster.homebackup.endpoints.rest.study;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.homebackup.service.study.StudyService;
import com.sandy.aster.homebackup.service.study.StudyService.DayDetail;
import com.sandy.aster.homebackup.service.study.StudyService.Journey;
import com.sandy.aster.homebackup.service.study.StudyService.TopicDetail;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping( "/Study" )
@RequiredArgsConstructor
public class StudyAPIs {

    private final StudyService studyService ;

    @GetMapping
    public ResponseEntity<AR<Journey>> getJourney() {
        return AR.success( studyService.getJourney() ) ;
    }

    @GetMapping( "/Day/{date}" )
    public ResponseEntity<AR<DayDetail>> getDay( @PathVariable LocalDate date ) {
        return AR.success( studyService.getDay( date ) ) ;
    }

    @GetMapping( "/Topic/{id}" )
    public ResponseEntity<AR<TopicDetail>> getTopic( @PathVariable long id ) {
        return AR.success( studyService.getTopic( id ) ) ;
    }
}
