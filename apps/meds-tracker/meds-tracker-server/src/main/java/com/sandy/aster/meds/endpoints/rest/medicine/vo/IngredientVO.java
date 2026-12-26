package com.sandy.aster.meds.endpoints.rest.medicine.vo;

import com.sandy.aster.meds.dao.composition.StrengthUnit;
import com.sandy.aster.meds.service.composition.Ingredient;

import java.math.BigDecimal;

/**
 * @param strength  Null, like its unit, if it isn't known
 * @param perAmount In the unit of the medicine. Null without a strength, or if that is in percent
 */
public record IngredientVO( long chemicalId, String name, BigDecimal strength, StrengthUnit strengthUnit, BigDecimal perAmount,
                            String action, String mechanism ) {

    public IngredientVO( Ingredient i ) {
        this( i.chemical().getId(), i.chemical().getName(), i.part().getStrength(), i.part().getStrengthUnit(), i.part().getPerAmount(),
              i.chemical().getAction(), i.chemical().getMechanism() ) ;
    }
}
