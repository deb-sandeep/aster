package com.sandy.aster.core.api;

import org.springframework.http.HttpStatus;

/** The request is valid, but not in the current state. */
public class ConflictException extends AsterException {

    public ConflictException( String message ) {
        this( message, null ) ;
    }

    public ConflictException( String message, Object data ) {
        super( HttpStatus.CONFLICT, message, data ) ;
    }
}
