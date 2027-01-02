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
    private static final String SPEECH_ROOT = "dictation" ;
    private static final int TIMEOUT_SECONDS = 180 ;

    private FirstSetup() {}

    static AppSetup of( CentralSetup central, Bounds bounds ) {
        List<String> local = names( central, bounds, LOCAL, Needs.TEXT ) ;
        List<String> free = names( central, bounds, Tier.FREE, Needs.TEXT ) ;
        Map<String, ModelUse> models = new LinkedHashMap<>() ;
        List<String> all = new ArrayList<>( local ) ;
        all.addAll( free ) ;
        addModels( all, models ) ;
        Map<String, Root> roots = new LinkedHashMap<>() ;
        roots.put( ROOT, new Root( all.isEmpty() ? List.of() : List.of( all.getFirst() ), false, 0 ) ) ;
        List<String> speech = names( central, bounds, LOCAL, Needs.SPEECH ) ;
        addModels( speech, models ) ;
        if( !speech.isEmpty() ) roots.put( SPEECH_ROOT, new Root( List.of( speech.getFirst() ), false, 0 ) ) ;
        return new AppSetup( roots, models ) ;
    }

    /** Each falls back to those after it. */
    private static void addModels( List<String> all, Map<String, ModelUse> models ) {
        for( String m : all ) {
            List<String> later = all.subList( all.indexOf( m ) + 1, all.size() ) ;
            Map<String, List<String>> fallback = later.isEmpty() ? Map.of() : Map.of( FailureKind.DEFAULT_GUARD, List.copyOf( later ) ) ;
            models.put( m, new ModelUse( true, 2, TIMEOUT_SECONDS, 1, false, null, null, null, true, false, 0, 0, fallback ) ) ;
        }
    }

    private static List<String> names( CentralSetup central, Bounds bounds, Tier tier, Needs needs ) {
        return central.models().entrySet().stream()
                .filter( e -> e.getValue().enabled() && central.gateways().get( e.getValue().gateway() ).enabled() )
                .map( Map.Entry::getKey ).filter( m -> central.can( m, needs ) && central.tierOf( m ) == tier && bounds.allows( m, tier ) ).toList() ;
    }
}
