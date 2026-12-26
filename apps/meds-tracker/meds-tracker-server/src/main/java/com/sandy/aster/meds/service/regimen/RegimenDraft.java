package com.sandy.aster.meds.service.regimen;

import com.sandy.aster.meds.dao.regimen.DayPattern;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

/**
 * Who takes how much of what, and when.
 *
 * @param weekdays Such as MON. Only for WEEKDAYS
 * @param monthDay From 1 to 31. Only for MONTHLY
 * @param endDate  The last day. Can be null
 */
public record RegimenDraft( long medicineId, BigDecimal morning, BigDecimal afternoon, BigDecimal evening,
                            BigDecimal night, DayPattern dayPattern, Set<String> weekdays, Integer intervalDays,
                            Integer monthDay, LocalDate startDate, LocalDate endDate, String note ) {}
