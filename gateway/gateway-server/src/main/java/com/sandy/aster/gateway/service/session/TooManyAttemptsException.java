package com.sandy.aster.gateway.service.session;

import com.sandy.aster.core.api.AsterException;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class TooManyAttemptsException extends AsterException {

    private final long seconds ;

    public TooManyAttemptsException( long seconds ) {
        super( HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Try again in " + seconds + " seconds.", null ) ;
        this.seconds = seconds ;
    }
}
