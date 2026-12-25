package com.sandy.aster.homebackup.service.command;

import java.io.IOException;

public class CommandFailedException extends IOException {

    public CommandFailedException( String message ) {
        super( message ) ;
    }
}
