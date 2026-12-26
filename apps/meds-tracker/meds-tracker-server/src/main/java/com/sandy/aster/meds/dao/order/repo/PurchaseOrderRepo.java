package com.sandy.aster.meds.dao.order.repo;

import com.sandy.aster.meds.dao.order.OrderKind;
import com.sandy.aster.meds.dao.order.OrderState;
import com.sandy.aster.meds.dao.order.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepo extends JpaRepository<PurchaseOrder, Long> {

    List<PurchaseOrder> findByState( OrderState state ) ;

    List<PurchaseOrder> findByStateNotOrderByOrderDateDescIdDesc( OrderState state ) ;

    Optional<PurchaseOrder> findFirstByKindAndOrderDateAndState( OrderKind kind, LocalDate orderDate, OrderState state ) ;

    boolean existsByKindAndOrderDateAndStateIn( OrderKind kind, LocalDate orderDate, Collection<OrderState> states ) ;
}
