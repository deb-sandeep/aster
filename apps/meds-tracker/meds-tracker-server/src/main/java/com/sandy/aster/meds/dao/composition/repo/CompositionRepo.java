package com.sandy.aster.meds.dao.composition.repo;

import com.sandy.aster.meds.dao.composition.Composition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CompositionRepo extends JpaRepository<Composition, Long> {

    List<Composition> findByMedicineIdOrderByPositionAscIdAsc( long medicineId ) ;

    List<Composition> findByChemicalId( long chemicalId ) ;

    boolean existsByMedicineId( long medicineId ) ;
}
