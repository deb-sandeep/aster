package com.sandy.aster.meds.endpoints.rest.person;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.person.Person;
import com.sandy.aster.meds.endpoints.rest.person.vo.PersonVO;
import com.sandy.aster.meds.endpoints.rest.person.vo.RegimenVO;
import com.sandy.aster.meds.endpoints.rest.person.vo.reqres.DayReq;
import com.sandy.aster.meds.endpoints.rest.person.vo.reqres.NameReq;
import com.sandy.aster.meds.endpoints.rest.person.vo.reqres.RegimenReq;
import com.sandy.aster.meds.service.medicine.MedicineService;
import com.sandy.aster.meds.service.person.PersonService;
import com.sandy.aster.meds.service.regimen.RegimenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping( "/Person" )
@RequiredArgsConstructor
public class PersonAPIs {

    private final PersonService personService ;
    private final RegimenService regimenService ;
    private final MedicineService medicineService ;
    private final Clock clock ;

    @GetMapping
    public ResponseEntity<AR<List<PersonVO>>> getPeople() {
        return AR.success( personService.getAll().stream().map( this::toVO ).toList() ) ;
    }

    @GetMapping( "/{id}" )
    public ResponseEntity<AR<PersonVO>> getPerson( @PathVariable long id ) {
        return AR.success( toVO( personService.get( id ) ) ) ;
    }

    @PostMapping
    public ResponseEntity<AR<PersonVO>> addPerson( @Valid @RequestBody NameReq req ) {
        return AR.success( toVO( personService.add( req.name() ) ) ) ;
    }

    @PutMapping( "/{id}" )
    public ResponseEntity<AR<PersonVO>> renamePerson( @PathVariable long id, @Valid @RequestBody NameReq req ) {
        return AR.success( toVO( personService.rename( id, req.name() ) ) ) ;
    }

    @DeleteMapping( "/{id}" )
    public ResponseEntity<AR<Boolean>> removePerson( @PathVariable long id ) {
        personService.remove( id ) ;
        return AR.success( true ) ;
    }

    @PostMapping( "/{id}/Regimen" )
    public ResponseEntity<AR<PersonVO>> start( @PathVariable long id, @Valid @RequestBody RegimenReq req ) {
        regimenService.start( id, req.toDraft() ) ;
        return getPerson( id ) ;
    }

    @PutMapping( "/Regimen/{regimenId}" )
    public ResponseEntity<AR<PersonVO>> correct( @PathVariable long regimenId, @Valid @RequestBody RegimenReq req ) {
        return getPerson( regimenService.correct( regimenId, req.toDraft() ).getPersonId() ) ;
    }

    @PostMapping( "/Regimen/{regimenId}/ChangeDose" )
    public ResponseEntity<AR<PersonVO>> changeDose( @PathVariable long regimenId, @Valid @RequestBody RegimenReq req ) {
        return getPerson( regimenService.changeDose( regimenId, req.toDraft() ).getPersonId() ) ;
    }

    @PostMapping( "/Regimen/{regimenId}/Stop" )
    public ResponseEntity<AR<PersonVO>> stop( @PathVariable long regimenId, @Valid @RequestBody DayReq req ) {
        return getPerson( regimenService.stop( regimenId, req.day() ).getPersonId() ) ;
    }

    @DeleteMapping( "/Regimen/{regimenId}" )
    public ResponseEntity<AR<Boolean>> deleteRegimen( @PathVariable long regimenId ) {
        regimenService.delete( regimenId ) ;
        return AR.success( true ) ;
    }

    private PersonVO toVO( Person person ) {
        Map<Long, Medicine> medicines = medicineService.getAllById() ;
        LocalDate today = LocalDate.now( clock ) ;
        return new PersonVO( person.getId(), person.getName(), regimenService.getOfPerson( person.getId() ).stream()
                .map( r -> new RegimenVO( r, person.getName(), medicines.get( r.getMedicineId() ), today ) ).toList() ) ;
    }
}
