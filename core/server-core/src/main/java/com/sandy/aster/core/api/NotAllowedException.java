package com.sandy.aster.core.api;

import org.springframework.http.HttpStatus;

/** The user lacks the role the action needs. */
public class NotAllowedException extends AsterException {

    public NotAllowedException() {
        super( HttpStatus.FORBIDDEN, "You are not allowed to do this", null ) ;
    }
}
