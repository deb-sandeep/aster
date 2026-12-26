package com.sandy.aster.meds.dao.stock.repo;

import com.sandy.aster.meds.dao.stock.StockEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockEntryRepo extends JpaRepository<StockEntry, Long> {

    List<StockEntry> findByMedicineIdOrderByEntryDateAscIdAsc( long medicineId ) ;

    boolean existsByMedicineId( long medicineId ) ;
}
