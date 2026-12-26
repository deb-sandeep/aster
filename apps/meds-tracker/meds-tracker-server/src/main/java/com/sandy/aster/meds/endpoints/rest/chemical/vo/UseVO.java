package com.sandy.aster.meds.endpoints.rest.chemical.vo;

import com.sandy.aster.meds.dao.composition.Composition;
import com.sandy.aster.meds.dao.composition.StrengthUnit;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.MedicineVO;
import com.sandy.aster.meds.service.stock.StockedMedicine;

import java.math.BigDecimal;

/** A medicine with a chemical, and how much of that is in it. The strength is as in an IngredientVO. */
public record UseVO( MedicineVO medicine, BigDecimal strength, StrengthUnit strengthUnit, BigDecimal perAmount ) {

    public UseVO( StockedMedicine medicine, Composition part ) {
        this( new MedicineVO( medicine ), part.getStrength(), part.getStrengthUnit(), part.getPerAmount() ) ;
    }
}
