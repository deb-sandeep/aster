package com.sandy.aster.core.api;

import org.springframework.http.HttpStatus;

/** The request itself is wrong, such as a missing or invalid value. */
public class InvalidRequestException extends AsterException {

    public InvalidRequestException( String message ) {
        this( message, null ) ;
    }

    public InvalidRequestException( String message, Object data ) {
        super( HttpStatus.BAD_REQUEST, message, data ) ;
    }
}
