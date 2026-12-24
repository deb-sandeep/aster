package com.sandy.aster.core.api;

import org.springframework.http.HttpStatus;

/** What the request refers to does not exist. */
public class NotFoundException extends AsterException {

    public NotFoundException( String message ) {
        this( message, null ) ;
    }

    public NotFoundException( String message, Object data ) {
        super( HttpStatus.NOT_FOUND, message, data ) ;
    }
}
