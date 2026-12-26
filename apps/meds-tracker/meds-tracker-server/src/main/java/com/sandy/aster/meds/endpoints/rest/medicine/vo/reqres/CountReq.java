package com.sandy.aster.meds.endpoints.rest.medicine.vo.reqres;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/** @param amounts What is there, by medicine. Those that weren't counted are left out */
public record CountReq( @NotNull LocalDate day, @NotNull Map<Long, BigDecimal> amounts ) {}
