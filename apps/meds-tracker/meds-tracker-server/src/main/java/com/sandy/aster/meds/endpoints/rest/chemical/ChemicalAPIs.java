package com.sandy.aster.meds.endpoints.rest.chemical;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.meds.dao.composition.Chemical;
import com.sandy.aster.meds.dao.composition.Composition;
import com.sandy.aster.meds.endpoints.rest.chemical.vo.ChemicalVO;
import com.sandy.aster.meds.endpoints.rest.chemical.vo.UseVO;
import com.sandy.aster.meds.service.composition.CompositionService;
import com.sandy.aster.meds.service.stock.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping( "/Chemical" )
@RequiredArgsConstructor
public class ChemicalAPIs {

    private final CompositionService compositionService ;
    private final StockService stockService ;

    @GetMapping( "/{id}" )
    public ResponseEntity<AR<ChemicalVO>> getChemical( @PathVariable long id ) {
        Chemical chemical = compositionService.getChemical( id ) ;
        Map<Long, Composition> uses = compositionService.getUses( id ) ;
        return AR.success( new ChemicalVO(
                id, chemical.getName(), chemical.getAction(), chemical.getMechanism(),
                stockService.getAll().stream().filter( m -> uses.containsKey( m.medicine().getId() ) )
                        .map( m -> new UseVO( m, uses.get( m.medicine().getId() ) ) ).toList() ) ) ;
    }
}
