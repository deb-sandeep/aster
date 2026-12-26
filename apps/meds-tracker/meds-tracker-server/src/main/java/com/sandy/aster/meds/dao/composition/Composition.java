package com.sandy.aster.meds.dao.composition;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.math.BigDecimal;

/** One chemical in a medicine. It is imported, and never changes by hand. */
@Data
@Entity
@Table( name = "composition" )
public class Composition {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private long medicineId ;
    private long chemicalId ;
    // Null, like its unit, if it isn't known
    private BigDecimal strength ;
    @Enumerated( EnumType.STRING )
    private StrengthUnit strengthUnit ;
    // In the unit of the medicine, such as 5 for 125 mg in 5 ml. Null without a strength, or if that is in percent
    private BigDecimal perAmount ;
    // The order on the pack
    private int position ;
}
