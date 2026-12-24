package com.sandy.aster.gateway.endpoints.rest.admin.user.vo.reqres;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record SetRolesReq( @NotBlank String appId, @NotNull Set<String> roles ) {}
