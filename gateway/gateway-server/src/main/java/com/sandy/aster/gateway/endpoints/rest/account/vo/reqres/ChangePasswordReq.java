package com.sandy.aster.gateway.endpoints.rest.account.vo.reqres;

import jakarta.validation.constraints.NotBlank;

public record ChangePasswordReq( @NotBlank String currentPassword, @NotBlank String newPassword ) {

    // Not the generated one, which would show the passwords
    @Override
    public String toString() {
        return "ChangePasswordReq" ;
    }
}
