package com.sandy.aster.meds.endpoints.rest.medicine;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.EntryVO;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.IngredientVO;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.MedicineDetailVO;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.MedicineVO;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.reqres.AddMedicineReq;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.reqres.CountReq;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.reqres.EntryReq;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.reqres.MedicineReq;
import com.sandy.aster.meds.endpoints.rest.person.vo.RegimenVO;
import com.sandy.aster.meds.service.composition.CompositionService;
import com.sandy.aster.meds.service.medicine.MedicineService;
import com.sandy.aster.meds.service.person.PersonService;
import com.sandy.aster.meds.service.regimen.RegimenService;
import com.sandy.aster.meds.service.stock.StockService;
import com.sandy.aster.meds.service.stock.StockedMedicine;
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
@RequestMapping( "/Medicine" )
@RequiredArgsConstructor
public class MedicineAPIs {

    private final MedicineService medicineService ;
    private final CompositionService compositionService ;
    private final StockService stockService ;
    private final RegimenService regimenService ;
    private final PersonService personService ;
    private final Clock clock ;

    @GetMapping
    public ResponseEntity<AR<List<MedicineVO>>> getMedicines() {
        return AR.success( stockService.getAll().stream().map( MedicineVO::new ).toList() ) ;
    }

    @GetMapping( "/{id}" )
    public ResponseEntity<AR<MedicineDetailVO>> getMedicine( @PathVariable long id ) {
        StockedMedicine stocked = stockService.get( id ) ;
        Medicine m = stocked.medicine() ;
        Map<Long, String> names = personService.getNames() ;
        LocalDate today = LocalDate.now( clock ) ;
        return AR.success( new MedicineDetailVO(
                new MedicineVO( stocked ),
                compositionService.getOfMedicine( id ).stream().map( IngredientVO::new ).toList(), m.getNotes(),
                medicineService.isFormFixed( id ),
                regimenService.getOfMedicine( id ).stream()
                        .map( r -> new RegimenVO( r, names.get( r.getPersonId() ), m, today ) ).toList(),
                stockService.getEntries( id ).stream().map( EntryVO::new ).toList() ) ) ;
    }

    @PostMapping
    public ResponseEntity<AR<MedicineDetailVO>> addMedicine( @Valid @RequestBody AddMedicineReq req ) {
        return getMedicine( medicineService.add( req.medicine().toDraft(), req.stock() ).getId() ) ;
    }

    @PutMapping( "/{id}" )
    public ResponseEntity<AR<MedicineDetailVO>> changeMedicine( @PathVariable long id, @Valid @RequestBody MedicineReq req ) {
        medicineService.change( id, req.toDraft() ) ;
        return getMedicine( id ) ;
    }

    @DeleteMapping( "/{id}" )
    public ResponseEntity<AR<Boolean>> deleteMedicine( @PathVariable long id ) {
        medicineService.delete( id ) ;
        return AR.success( true ) ;
    }

    @PostMapping( "/{id}/Stock" )
    public ResponseEntity<AR<MedicineDetailVO>> addEntry( @PathVariable long id, @Valid @RequestBody EntryReq req ) {
        stockService.addEntry( id, req.day(), req.kind(), req.amount(), req.note() ) ;
        return getMedicine( id ) ;
    }

    @DeleteMapping( "/{id}/Stock/{entryId}" )
    public ResponseEntity<AR<MedicineDetailVO>> deleteEntry( @PathVariable long id, @PathVariable long entryId ) {
        stockService.deleteEntry( id, entryId ) ;
        return getMedicine( id ) ;
    }

    @PostMapping( "/Count" )
    public ResponseEntity<AR<List<MedicineVO>>> count( @Valid @RequestBody CountReq req ) {
        stockService.count( req.day(), req.amounts() ) ;
        return getMedicines() ;
    }

    /** Like a count, but the amounts are added to what is there. */
    @PostMapping( "/Add" )
    public ResponseEntity<AR<List<MedicineVO>>> add( @Valid @RequestBody CountReq req ) {
        stockService.add( req.day(), req.amounts() ) ;
        return getMedicines() ;
    }
}
