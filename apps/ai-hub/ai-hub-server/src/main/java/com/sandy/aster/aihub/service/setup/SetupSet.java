package com.sandy.aster.aihub.service.setup;

import com.sandy.aster.aihub.service.routing.Route;
import lombok.Getter;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Everything that is in force at one moment. It never changes: a change makes another one. */
public final class SetupSet {

    /** @param setupVersion ID of the version of its routing */
    public record App( long id, String name, boolean enabled, Bounds bounds, AppSetup setup, Long setupVersion ) {}

    @Getter private final CentralSetup central ;
    @Getter private final Long centralVersion ;
    @Getter private final Map<Long, App> apps ;
    private final Map<String, String> gatewayKeys ;
    private final Map<String, Route> routes = new ConcurrentHashMap<>() ;

    SetupSet( CentralSetup central, Long centralVersion, Map<Long, App> apps, Map<String, String> gatewayKeys ) {
        this.central = central ;
        this.centralVersion = centralVersion ;
        this.apps = Map.copyOf( apps ) ;
        this.gatewayKeys = Map.copyOf( gatewayKeys ) ;
    }

    /** @return Null if the gateway has none */
    public String keyOf( String gateway ) { return gatewayKeys.get( gateway ) ; }

    public boolean hasKey( String gateway ) { return gatewayKeys.containsKey( gateway ) ; }

    /** @param images Only models that can read images */
    public Optional<Route> routeOf( long appId, String root, boolean images ) {
        App app = apps.get( appId ) ;
        if( app == null || !app.setup().roots().containsKey( root ) ) return Optional.empty() ;
        return Optional.of( routes.computeIfAbsent( appId + "/" + images + "/" + root, k -> {
            Route route = Routes.of( app.setup().roots().get( root ), app.setup(), central, app.bounds() ) ;
            return images ? route.only( m -> central.models().get( m ).images() ) : route ;
        } ) ) ;
    }
}
