package com.sandy.aster.core.manifest;

import lombok.Getter;

import java.util.List;

@Getter
public class InvalidManifestException extends RuntimeException {

    private final List<String> problems ;

    public InvalidManifestException( List<String> problems ) {
        super( "Invalid app.json: " + String.join( "; ", problems ) ) ;
        this.problems = List.copyOf( problems ) ;
    }
}
