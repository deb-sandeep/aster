package com.sandy.aster.gateway.endpoints.rest.admin.user.vo.reqres;

import com.sandy.aster.gateway.dao.user.GatewayRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateUserReq( @NotBlank String displayName, @NotNull GatewayRole gatewayRole,
                             @NotNull Boolean enabled ) {}
