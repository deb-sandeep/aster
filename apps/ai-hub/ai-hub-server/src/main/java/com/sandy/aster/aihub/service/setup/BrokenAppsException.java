package com.sandy.aster.aihub.service.setup;

import com.sandy.aster.core.api.AsterException;
import org.springframework.http.HttpStatus;

import java.util.List;

/** A central change would make the routing of applications unusable. It can be saved all the same. */
public class BrokenAppsException extends AsterException {

    BrokenAppsException( List<String> problems ) {
        super( HttpStatus.CONFLICT, "This breaks the routing of applications", problems ) ;
    }
}
