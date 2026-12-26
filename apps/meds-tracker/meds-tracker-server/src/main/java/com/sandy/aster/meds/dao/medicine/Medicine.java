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

/** One exact product. The same substance of another brand, strength or pack is another medicine. */
@Data
@Entity
@Table( name = "medicine" )
public class Medicine {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String name ;
    // Such as 10 mg. Can be null
    private String strength ;
    @Enumerated( EnumType.STRING )
    private Form form ;
    @Enumerated( EnumType.STRING )
    private PackType packType ;
    // In the unit of the form
    private BigDecimal packSize ;

    // All four can be null
    private String composition ;
    private String purpose ;
    private String mechanism ;
    private String notes ;

    private Instant deletedAt ;

    /** With the strength, as on the box. */
    public String getFullName() {
        return strength == null ? name : name + " " + strength ;
    }
}
