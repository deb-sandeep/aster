package com.sandy.aster.meds.endpoints.rest.medicine.vo.reqres;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.medicine.PackType;
import com.sandy.aster.meds.service.medicine.MedicineDraft;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record MedicineReq( @NotBlank @Size( max = 100 ) String name,
                           @NotNull Form form, @NotNull PackType packType, @NotNull BigDecimal packSize,
                           BigDecimal packPrice,
                           @Size( max = 5000 ) String composition, @Size( max = 5000 ) String purpose,
                           @Size( max = 5000 ) String mechanism, @Size( max = 5000 ) String notes ) {

    public MedicineDraft toDraft() {
        return new MedicineDraft( name, form, packType, packSize, packPrice, composition, purpose, mechanism, notes ) ;
    }
}
