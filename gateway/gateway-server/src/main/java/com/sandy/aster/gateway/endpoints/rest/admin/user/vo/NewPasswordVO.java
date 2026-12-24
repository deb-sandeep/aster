package com.sandy.aster.gateway.endpoints.rest.admin.user.vo;

import com.sandy.aster.gateway.service.user.UserService.NewPassword;

public record NewPasswordVO( long id, String oneTimePassword ) {

    public NewPasswordVO( NewPassword p ) {
        this( p.userId(), p.password() ) ;
    }
}
