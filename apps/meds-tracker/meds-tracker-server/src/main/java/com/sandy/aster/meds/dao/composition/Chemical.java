package com.sandy.aster.meds.dao.composition;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

/** An active substance, by its plain name without the salt. It is imported, and never changes by hand. */
@Data
@Entity
@Table( name = "chemical" )
public class Chemical {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String name ;
    // What it does. Can be null
    private String action ;
    // How it acts. Can be null
    private String mechanism ;
}
