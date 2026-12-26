package com.sandy.aster.meds.endpoints.rest.medicine.vo.reqres;

import com.sandy.aster.meds.dao.stock.EntryKind;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EntryReq( @NotNull LocalDate day, @NotNull EntryKind kind, @NotNull BigDecimal amount,
                        @Size( max = 500 ) String note ) {}
