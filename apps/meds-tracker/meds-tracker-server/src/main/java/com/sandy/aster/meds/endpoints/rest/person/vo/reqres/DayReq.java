package com.sandy.aster.meds.endpoints.rest.person.vo.reqres;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record DayReq( @NotNull LocalDate day ) {}
