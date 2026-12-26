package com.sandy.aster.meds.service.composition;

import com.sandy.aster.meds.dao.composition.Chemical;
import com.sandy.aster.meds.dao.composition.Composition;
import com.sandy.aster.meds.dao.composition.repo.ChemicalRepo;
import com.sandy.aster.meds.dao.composition.repo.CompositionRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompositionService {

    private final CompositionRepo compositionRepo ;
    private final ChemicalRepo chemicalRepo ;

    /** What is in a medicine, in the order on its pack. Empty if it isn't known. */
    public List<Ingredient> getOfMedicine( long medicineId ) {
        List<Composition> parts = compositionRepo.findByMedicineIdOrderByPositionAscIdAsc( medicineId ) ;
        Map<Long, Chemical> chemicals = chemicalRepo.findAllById( parts.stream().map( Composition::getChemicalId ).toList() )
                .stream().collect( Collectors.toMap( Chemical::getId, Function.identity() ) ) ;
        return parts.stream().map( p -> new Ingredient( chemicals.get( p.getChemicalId() ), p ) ).toList() ;
    }
}
