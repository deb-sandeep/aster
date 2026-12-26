package com.sandy.aster.meds.dao.order.repo;

import com.sandy.aster.meds.dao.order.PurchaseItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PurchaseItemRepo extends JpaRepository<PurchaseItem, Long> {

    List<PurchaseItem> findByOrderIdOrderById( long orderId ) ;

    List<PurchaseItem> findByOrderIdInOrderById( Collection<Long> orderIds ) ;

    Optional<PurchaseItem> findByOrderIdAndMedicineId( long orderId, long medicineId ) ;

    boolean existsByMedicineId( long medicineId ) ;
}
