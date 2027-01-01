package com.sandy.aster.aihub.service.provider;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What came back, before anybody has looked at it. */
public record RawReply( int status, Map<String, List<String>> headers, String body ) {

    Optional<String> header( String name ) {
        return headers.entrySet().stream().filter( e -> e.getKey().equalsIgnoreCase( name ) )
                      .flatMap( e -> e.getValue().stream() ).findFirst() ;
    }
}
