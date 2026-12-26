package com.sandy.aster.meds.dao.medicine;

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

/** One exact product, by its brand name. The same substance of another brand is another medicine. */
@Data
@Entity
@Table( name = "medicine" )
public class Medicine {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    // The brand name, which also tells the strength
    private String name ;
    @Enumerated( EnumType.STRING )
    private Form form ;
    @Enumerated( EnumType.STRING )
    private PackType packType ;
    // In the unit of the form
    private BigDecimal packSize ;
    // Of one pack, in rupees. Null if it isn't known
    private BigDecimal packPrice ;

    // These three are to be imported, and never change by hand. Null until then
    private String composition ;
    private String purpose ;
    private String mechanism ;
    // Can be null
    private String notes ;

    private Instant deletedAt ;
}
