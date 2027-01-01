package com.sandy.aster.aihub.service.setup;

import com.sandy.aster.aihub.service.routing.FailureKind;
import com.sandy.aster.aihub.service.setup.AppSetup.ModelUse;
import com.sandy.aster.aihub.service.setup.AppSetup.Root;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.sandy.aster.aihub.service.setup.Tier.*;

/** What a new application starts with: local models first, and free ones after them. Paid ones are left for a person to add. */
final class FirstSetup {

    private static final String ROOT = "default" ;
    private static final int TIMEOUT_SECONDS = 180 ;

    private FirstSetup() {}

    static AppSetup of( CentralSetup central, Bounds bounds ) {
        List<String> local = names( central, bounds, LOCAL ) ;
        List<String> free = names( central, bounds, Tier.FREE ) ;
        Map<String, ModelUse> models = new LinkedHashMap<>() ;
        List<String> all = new ArrayList<>( local ) ;
        all.addAll( free ) ;
        for( String m : all ) {
            List<String> later = all.subList( all.indexOf( m ) + 1, all.size() ) ;
            Map<String, List<String>> fallback = later.isEmpty() ? Map.of() : Map.of( FailureKind.DEFAULT_GUARD, List.copyOf( later ) ) ;
            models.put( m, new ModelUse( true, 2, TIMEOUT_SECONDS, 1, false, null, null, null, true, false, 0, 0, fallback ) ) ;
        }
        List<String> first = all.isEmpty() ? List.of() : List.of( all.getFirst() ) ;
        return new AppSetup( Map.of( ROOT, new Root( first, false, 0 ) ), models ) ;
    }

    private static List<String> names( CentralSetup central, Bounds bounds, Tier tier ) {
        return central.models().entrySet().stream()
                .filter( e -> e.getValue().enabled() && central.gateways().get( e.getValue().gateway() ).enabled() )
                .map( Map.Entry::getKey ).filter( m -> central.tierOf( m ) == tier && bounds.allows( m, tier ) ).toList() ;
    }
}
