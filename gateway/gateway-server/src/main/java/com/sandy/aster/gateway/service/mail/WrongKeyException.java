package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.AsterException;
import org.springframework.http.HttpStatus;

public class WrongKeyException extends AsterException {

    public WrongKeyException() {
        super( HttpStatus.UNAUTHORIZED, "The key is missing, wrong or revoked", null ) ;
    }
}
