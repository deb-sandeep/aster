package com.sandy.aster.meds.dao.order;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDate;

/** A draft only remembers the numbers that were changed by hand. The rest is calculated. */
@Data
@Entity
@Table( name = "purchase_order" )
public class PurchaseOrder {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    @Enumerated( EnumType.STRING )
    private OrderKind kind ;
    // The order day it belongs to, whenever it was placed
    private LocalDate orderDate ;
    // The first day it no longer has to last for
    private LocalDate coversUntil ;
    // Of the whole order. 0 if there is none
    private int discountPercent ;
    @Enumerated( EnumType.STRING )
    private OrderState state ;
    private LocalDate placedOn ;
    private LocalDate expectedOn ;
    private LocalDate closedOn ;
}
