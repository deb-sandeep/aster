package com.sandy.aster.meds.endpoints.rest.order.vo.reqres;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.Map;

/** @param packs What came, by medicine. 0 if nothing did */
public record ReceiveReq( @NotNull LocalDate day, @NotNull Map<Long, Integer> packs ) {}
