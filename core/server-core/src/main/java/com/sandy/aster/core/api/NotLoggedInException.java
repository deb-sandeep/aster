package com.sandy.aster.core.api;

import org.springframework.http.HttpStatus;

/** The action needs a logged in user. */
public class NotLoggedInException extends AsterException {

    public NotLoggedInException() {
        super( HttpStatus.UNAUTHORIZED, "Please log in", null ) ;
    }
}
