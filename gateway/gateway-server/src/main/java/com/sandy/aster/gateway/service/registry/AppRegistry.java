package com.sandy.aster.gateway.service.registry;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** The applications that can be reached now. Replaced as a whole by the scanner. */
@Component
public class AppRegistry {

    private volatile Map<String, HostedApp> apps = Map.of() ;

    public Optional<HostedApp> find( String id ) {
        return Optional.ofNullable( apps.get( id ) ) ;
    }

    /** Ordered by ID. */
    public Collection<HostedApp> all() {
        return apps.values() ;
    }

    Map<String, HostedApp> asMap() {
        return apps ;
    }

    void replace( Map<String, HostedApp> next ) {
        // Not Map.copyOf, which would lose the order
        apps = Collections.unmodifiableMap( new TreeMap<>( next ) ) ;
    }
}
