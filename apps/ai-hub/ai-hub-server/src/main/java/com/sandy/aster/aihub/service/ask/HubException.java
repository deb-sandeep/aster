package com.sandy.aster.aihub.service.ask;

import com.sandy.aster.core.api.AsterException;
import org.springframework.http.HttpStatus;

/** Why the hub can't do what an application asks, apart from mistakes in the request. */
public class HubException extends AsterException {

    public HubException( HttpStatus status, String message, Object data ) { super( status, message, data ) ; }

    static HubException tooLarge() { return new HubException( HttpStatus.CONTENT_TOO_LARGE, "A request can have 20 MB at most", null ) ; }

    static HubException cantWork( String why ) { return new HubException( HttpStatus.SERVICE_UNAVAILABLE, why, null ) ; }

    static HubException queueFull( int max ) {
        return new HubException( HttpStatus.TOO_MANY_REQUESTS, max + " jobs of this application are waiting already", null ) ;
    }
}
