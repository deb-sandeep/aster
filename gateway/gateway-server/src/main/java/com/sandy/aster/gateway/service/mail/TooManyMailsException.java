package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.AsterException;
import org.springframework.http.HttpStatus;

public class TooManyMailsException extends AsterException {

    public TooManyMailsException( int limit ) {
        super( HttpStatus.TOO_MANY_REQUESTS, "More than " + limit + " mails in an hour. Try again later.", null ) ;
    }
}
