package com.sandy.aster.meds.endpoints.rest.person.vo.reqres;

import com.sandy.aster.meds.dao.regimen.DayPattern;
import com.sandy.aster.meds.service.regimen.RegimenDraft;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

public record RegimenReq( @NotNull Long medicineId, BigDecimal morning, BigDecimal afternoon, BigDecimal evening,
                          BigDecimal night, @NotNull DayPattern dayPattern, Set<String> weekdays, Integer intervalDays,
                          Integer monthDay, @NotNull LocalDate startDate, LocalDate endDate, @Size( max = 500 ) String note ) {

    public RegimenDraft toDraft() {
        return new RegimenDraft( medicineId, morning, afternoon, evening, night, dayPattern, weekdays, intervalDays,
                                 monthDay, startDate, endDate, note ) ;
    }
}
