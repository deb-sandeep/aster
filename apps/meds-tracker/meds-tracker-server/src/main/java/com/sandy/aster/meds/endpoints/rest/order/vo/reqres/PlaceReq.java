package com.sandy.aster.meds.endpoints.rest.order.vo.reqres;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.Map;

/** @param packs By medicine, as the page shows them, without those of which nothing is bought */
public record PlaceReq( @NotNull LocalDate orderDate, @NotNull Map<Long, Integer> packs ) {}
