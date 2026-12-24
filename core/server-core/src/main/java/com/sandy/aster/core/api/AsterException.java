package com.sandy.aster.core.api;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * A failure the caller should know about. Its message is shown to the user,
 * so it must not contain internal details.
 */
@Getter
public abstract class AsterException extends RuntimeException {

    private final HttpStatus status ;

    // Optional, e.g. a list of validation errors. Returned as the AR's data.
    private final transient Object data ;

    protected AsterException( HttpStatus status, String message, Object data ) {
        super( message ) ;
        this.status = status ;
        this.data = data ;
    }
}
