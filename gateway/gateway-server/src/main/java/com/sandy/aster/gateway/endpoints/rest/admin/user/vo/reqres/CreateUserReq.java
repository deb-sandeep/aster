package com.sandy.aster.gateway.endpoints.rest.admin.user.vo.reqres;

import com.sandy.aster.gateway.dao.user.GatewayRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateUserReq( @NotBlank String loginName, @NotBlank String displayName,
                             @NotNull GatewayRole gatewayRole ) {}
