package com.sandy.aster.meds.dao.order;

import com.sandy.aster.meds.dao.medicine.PackType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Entity
@Table( name = "purchase_item" )
public class PurchaseItem {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private long orderId ;
    private long medicineId ;
    @Enumerated( EnumType.STRING )
    private PackType packType ;
    private BigDecimal packSize ;
    // In rupees, when it was ordered. Null if it wasn't known
    private BigDecimal packPrice ;
    private int suggestedPacks ;
    private int orderedPacks ;
    // Null until it is known
    private Integer receivedPacks ;
}
