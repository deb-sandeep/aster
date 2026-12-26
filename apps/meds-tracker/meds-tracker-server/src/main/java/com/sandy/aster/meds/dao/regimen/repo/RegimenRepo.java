package com.sandy.aster.meds.dao.regimen.repo;

import com.sandy.aster.meds.dao.regimen.Regimen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RegimenRepo extends JpaRepository<Regimen, Long> {

    List<Regimen> findByPersonIdOrderByStartDateDesc( long personId ) ;

    List<Regimen> findByMedicineIdOrderByStartDateDesc( long medicineId ) ;

    List<Regimen> findByPersonIdAndMedicineId( long personId, long medicineId ) ;

    boolean existsByMedicineId( long medicineId ) ;
}
