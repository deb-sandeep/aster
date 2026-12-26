package com.sandy.aster.meds.endpoints.rest.person.vo;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.regimen.DayPattern;
import com.sandy.aster.meds.dao.regimen.Regimen;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** @param current It lasts today or begins later */
public record RegimenVO( long id, long personId, String personName, long medicineId, String medicineName, Form form,
                         BigDecimal morning, BigDecimal afternoon, BigDecimal evening, BigDecimal night,
                         DayPattern dayPattern, List<String> weekdays, Integer intervalDays, Integer monthDay,
                         LocalDate startDate, LocalDate endDate, String note, boolean current ) {

    public RegimenVO( Regimen r, String personName, Medicine m, LocalDate today ) {
        this( r.getId(), r.getPersonId(), personName, r.getMedicineId(), m.getName(), m.getForm(),
              r.getMorning(), r.getAfternoon(), r.getEvening(), r.getNight(), r.getDayPattern(),
              r.getWeekdays() == null ? List.of() : List.of( r.getWeekdays().split( "," ) ), r.getIntervalDays(),
              r.getMonthDay(), r.getStartDate(), r.getEndDate(), r.getNote(), r.isCurrentOrLater( today ) ) ;
    }
}
