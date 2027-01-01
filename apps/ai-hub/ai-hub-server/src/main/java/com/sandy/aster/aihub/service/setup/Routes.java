package com.sandy.aster.aihub.service.setup;

import com.sandy.aster.aihub.service.routing.Route;
import com.sandy.aster.aihub.service.setup.AppSetup.ModelUse;
import com.sandy.aster.aihub.service.setup.AppSetup.Root;
import com.sandy.aster.aihub.service.setup.CentralSetup.Gateway;
import com.sandy.aster.aihub.service.setup.CentralSetup.Model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.sandy.aster.aihub.service.setup.Tier.*;

/** Makes the route of a root from both levels of the configuration. */
public final class Routes {

    private Routes() {}

    /** Only models that the application may use are in it, so nothing that follows a route can leave the bounds. */
    public static Route of( Root root, AppSetup app, CentralSetup central, Bounds bounds ) {
        Map<String, Route.Node> nodes = new LinkedHashMap<>() ;
        app.models().forEach( ( name, use ) -> {
            if( whyUnusable( name, app, central, bounds, root ) != null ) return ;
            Map<String, List<String>> fallback = new LinkedHashMap<>() ;
            use.fallback().forEach( ( guard, list ) -> fallback.put( guard, usable( list, app, central, bounds, root ) ) ) ;
            String model = central.resolve( name ) ;
            nodes.put( model, new Route.Node( central.tierOf( model ), use.retries(), fallback ) ) ;
        } ) ;
        return new Route( usable( root.models(), app, central, bounds, root ), nodes ) ;
    }

    /** @return Null if it can be used */
    public static String whyUnusable( String name, AppSetup app, CentralSetup central, Bounds bounds, Root root ) {
        String id = central.resolve( name ) ;
        Model model = central.models().get( id ) ;
        if( model == null ) return "it doesn't exist" ;
        ModelUse use = useOf( name, app, central ) ;
        if( use == null ) return "it isn't among the models of the application" ;
        if( !use.enabled() ) return "the application has turned it off" ;
        if( !model.enabled() ) return "it is turned off" ;
        Gateway gateway = central.gateways().get( model.gateway() ) ;
        if( gateway == null || !gateway.enabled() ) return "its gateway is turned off" ;
        Tier tier = central.tierOf( id ) ;
        if( root.localOnly() && tier != LOCAL ) return "the root is only for local models" ;
        if( !bounds.allows( id, tier ) ) return "the application isn't allowed to use it" ;
        return null ;
    }

    /** What the application says about a model, which it can name by an alias. */
    public static ModelUse useOf( String name, AppSetup app, CentralSetup central ) {
        String id = central.resolve( name ) ;
        return app.models().entrySet().stream().filter( e -> central.resolve( e.getKey() ).equals( id ) )
                  .map( Map.Entry::getValue ).findFirst().orElse( null ) ;
    }

    private static List<String> usable( List<String> names, AppSetup app, CentralSetup central, Bounds bounds, Root root ) {
        return names.stream().filter( m -> whyUnusable( m, app, central, bounds, root ) == null ).map( central::resolve )
                    .distinct().toList() ;
    }
}
