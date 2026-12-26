package com.sandy.aster.meds.endpoints.rest.need.vo;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.medicine.PackType;
import com.sandy.aster.meds.service.need.MonthlyNeed;

import java.math.BigDecimal;
import java.util.List;

/** @param packPrice In rupees. Null if it isn't known */
public record MonthlyNeedVO( long medicineId, String name, Form form, PackType packType, BigDecimal packSize,
                             BigDecimal packPrice, BigDecimal amount, List<String> takenBy ) {

    public MonthlyNeedVO( MonthlyNeed n ) {
        this( n.medicine().getId(), n.medicine().getName(), n.medicine().getForm(), n.medicine().getPackType(),
              n.medicine().getPackSize(), n.medicine().getPackPrice(), n.amount(), n.takenBy() ) ;
    }
}
