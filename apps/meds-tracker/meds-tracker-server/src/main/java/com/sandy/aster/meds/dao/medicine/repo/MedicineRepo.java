package com.sandy.aster.meds.dao.medicine.repo;

import com.sandy.aster.meds.dao.medicine.Medicine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MedicineRepo extends JpaRepository<Medicine, Long> {

    List<Medicine> findByDeletedAtIsNullOrderByNameAscStrengthAsc() ;
}
