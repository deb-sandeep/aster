package com.sandy.aster.aihub.service.routing;

import com.sandy.aster.aihub.service.setup.Tier;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Where the jobs of one root can go, with aliases resolved and everything
 * left out that the application may not use.
 *
 * @param entry  Models that a job starts on
 * @param models Every model that it can reach
 */
public record Route( List<String> entry, Map<String, Node> models ) {

    /** @param fallback By guard, as in the configuration */
    public record Node( Tier tier, int retries, Map<String, List<String>> fallback ) {

        /** The models to go on with. A cut off reply follows the list for bad ones, if it has none of its own. */
        List<String> after( FailureKind kind ) {
            // OTHER has no list of its own
            List<String> list = kind.guard() == null ? null : fallback.get( kind.guard() ) ;
            if( list == null && kind == FailureKind.TRUNCATED ) list = fallback.get( FailureKind.BAD_REPLY.guard() ) ;
            if( list == null ) list = fallback.get( FailureKind.DEFAULT_GUARD ) ;
            return list == null ? List.of() : list ;
        }
    }

    /** The same route without the other models. */
    public Route only( Predicate<String> wanted ) {
        Map<String, Node> kept = new LinkedHashMap<>() ;
        models.forEach( ( name, n ) -> {
            if( !wanted.test( name ) ) return ;
            Map<String, List<String>> lists = new LinkedHashMap<>() ;
            n.fallback().forEach( ( guard, list ) -> lists.put( guard, list.stream().filter( wanted ).toList() ) ) ;
            kept.put( name, new Node( n.tier(), n.retries(), lists ) ) ;
        } ) ;
        return new Route( entry.stream().filter( wanted ).toList(), kept ) ;
    }

    /** What a job can get to from its entry models. */
    public Set<String> reachable() {
        Set<String> reached = new LinkedHashSet<>() ;
        entry.forEach( m -> reach( m, reached ) ) ;
        return reached ;
    }

    private void reach( String model, Set<String> reached ) {
        Node node = models.get( model ) ;
        if( node == null || !reached.add( model ) ) return ;
        node.fallback().values().forEach( list -> list.forEach( m -> reach( m, reached ) ) ) ;
    }
}
