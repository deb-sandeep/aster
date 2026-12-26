package com.sandy.aster.meds.service.medicine;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.medicine.PackType;

import java.math.BigDecimal;

/** What can be entered for a medicine. Only strength and the descriptions can be null. */
public record MedicineDraft( String name, String strength, Form form, PackType packType, BigDecimal packSize,
                             String composition, String purpose, String mechanism, String notes ) {}
