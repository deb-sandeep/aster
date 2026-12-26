package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.AsterException;
import org.springframework.http.HttpStatus;

public class MailNotReadyException extends AsterException {

    public MailNotReadyException() {
        super( HttpStatus.SERVICE_UNAVAILABLE, "Mail isn't set up. An admin can do it in Admin > Mail.", null ) ;
    }
}
