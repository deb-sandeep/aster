package com.sandy.aster.meds.dao.stock;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Data
@Entity
@Table( name = "stock_entry" )
public class StockEntry {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private long medicineId ;
    private LocalDate entryDate ;
    @Enumerated( EnumType.STRING )
    private EntryKind kind ;
    // Below 0 if something was removed
    private BigDecimal amount ;
    // Null if it didn't come from an order
    private Long orderItemId ;
    private String note ;
    private Instant createdAt ;
}
