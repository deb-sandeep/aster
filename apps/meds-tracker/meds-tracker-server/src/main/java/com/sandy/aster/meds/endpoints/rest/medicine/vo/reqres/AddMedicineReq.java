package com.sandy.aster.meds.endpoints.rest.medicine.vo.reqres;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** @param stock What is there today, in the medicine's unit. Null if it wasn't counted */
public record AddMedicineReq( @NotNull @Valid MedicineReq medicine, BigDecimal stock ) {}
