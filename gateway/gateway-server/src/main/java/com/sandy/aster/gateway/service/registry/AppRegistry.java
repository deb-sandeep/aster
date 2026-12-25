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
    private volatile Map<String, String> problems = Map.of() ;

    public Optional<HostedApp> find( String id ) {
        return Optional.ofNullable( apps.get( id ) ) ;
    }

    /** Ordered by ID. */
    public Collection<HostedApp> all() {
        return apps.values() ;
    }

    /** By application ID: why its current release isn't the one in use. */
    public Map<String, String> problems() {
        return problems ;
    }

    Map<String, HostedApp> asMap() {
        return apps ;
    }

    void replace( Map<String, HostedApp> next, Map<String, String> problems ) {
        this.problems = Map.copyOf( problems ) ;
        // Not Map.copyOf, which would lose the order
        apps = Collections.unmodifiableMap( new TreeMap<>( next ) ) ;
    }
}
