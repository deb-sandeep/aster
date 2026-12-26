package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.AsterException;
import org.springframework.http.HttpStatus;

public class MailTooLargeException extends AsterException {

    public MailTooLargeException() {
        super( HttpStatus.CONTENT_TOO_LARGE, "The mail has more than " + ( MailDraft.MAX_BYTES >> 20 ) + " MB", null ) ;
    }
}
