package com.sandy.aster.meds.dao.medicine;

import lombok.Getter;

import java.math.BigDecimal;

/** Decides what a medicine is counted in. The pages have the same list, in entities/form.ts. */
@Getter
public enum Form {

    TABLET( "tablet", "tablets", "0.25", PackType.STRIP ),
    CAPSULE( "capsule", "capsules", "1", PackType.STRIP ),
    SYRUP( "ml", "ml", "0.5", PackType.BOTTLE ),
    SPRAY( "puff", "puffs", "1", PackType.UNIT ) ;

    private final String unit ;
    private final String units ;
    // Every dose is a multiple of it
    private final BigDecimal smallestDose ;
    private final PackType usualPack ;

    Form( String unit, String units, String smallestDose, PackType usualPack ) {
        this.unit = unit ;
        this.units = units ;
        this.smallestDose = new BigDecimal( smallestDose ) ;
        this.usualPack = usualPack ;
    }
}
