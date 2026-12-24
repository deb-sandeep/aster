package com.sandy.aster.gateway.endpoints.rest.session.vo.reqres;

import jakarta.validation.constraints.NotBlank;

public record LoginReq( @NotBlank String loginName, @NotBlank String password ) {

    // Not the generated one, which would show the password
    @Override
    public String toString() {
        return "LoginReq" ;
    }
}
