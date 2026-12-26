package com.sandy.aster.meds.endpoints.rest.person.vo.reqres;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NameReq( @NotBlank @Size( max = 60 ) String name ) {}
