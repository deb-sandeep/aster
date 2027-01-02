package com.sandy.aster.aihub.service.setup;

import com.sandy.aster.aihub.service.routing.FailureKind;
import com.sandy.aster.aihub.service.setup.AppSetup.ModelUse;
import com.sandy.aster.aihub.service.setup.AppSetup.Root;
import com.sandy.aster.aihub.service.setup.AppSetup.Sampler;
import com.sandy.aster.aihub.service.setup.CentralSetup.Gateway;
import com.sandy.aster.aihub.service.setup.CentralSetup.Model;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/** Finds every mistake in a configuration, each with its exact place. Nothing with a mistake comes into force. */
public final class SetupChecker {

    private static final String NAME = "[A-Za-z0-9][A-Za-z0-9 ._-]{0,63}" ;
    private static final String MODEL_NAME = "[A-Za-z0-9][A-Za-z0-9 ._:/@+-]{0,127}" ;
    private static final Set<String> EFFORTS = Set.of( "low", "medium", "high" ) ;
    private static final int MAX_PARALLEL = 64 ;
    private static final int MAX_TIMEOUT = 3600 ;

    private final List<String> problems = new ArrayList<>() ;

    private SetupChecker() {}

    public static List<String> check( CentralSetup setup ) {
        SetupChecker c = new SetupChecker() ;
        setup.gateways().forEach( c::gateway ) ;
        Map<String, String> sent = new HashMap<>() ;
        setup.models().forEach( ( name, m ) -> c.model( setup, name, m, sent ) ) ;
        setup.aliases().forEach( ( alias, name ) -> c.alias( setup, alias, name ) ) ;
        return c.problems ;
    }

    public static List<String> check( AppSetup app, CentralSetup central, Bounds bounds ) {
        SetupChecker c = new SetupChecker() ;
        Set<String> known = new HashSet<>() ;
        app.models().forEach( ( name, use ) -> c.use( name, use, app, central, known ) ) ;
        if( app.roots().isEmpty() ) c.add( "roots", "needs at least one root" ) ;
        app.roots().forEach( ( name, root ) -> c.root( name, root, app, central, bounds ) ) ;
        return c.problems ;
    }

    private void gateway( String name, Gateway g ) {
        String at = "gateways." + name ;
        if( !name.matches( NAME ) ) add( at, "can only have letters, digits, spaces, '.', '_' and '-'" ) ;
        if( g.type() == null ) add( at + ".type", "is missing" ) ;
        if( !isHttp( g.url() ) ) add( at + ".url", "must be an address that begins with http:// or https://" ) ;
        range( at + ".connectTimeoutSeconds", g.connectTimeoutSeconds(), 1, 60 ) ;
        range( at + ".cooldownSeconds", g.cooldownSeconds(), 1, 86_400 ) ;
        limits( at, g.maxParallel(), g.rpm(), g.rpd() ) ;
    }

    private void model( CentralSetup setup, String name, Model m, Map<String, String> sent ) {
        String at = "models." + name ;
        if( !name.matches( MODEL_NAME ) ) add( at, "has a character that isn't allowed" ) ;
        if( !setup.gateways().containsKey( m.gateway() ) ) {
            add( at + ".gateway", "names '" + m.gateway() + "', which doesn't exist" ) ;
            return ;
        }
        String id = m.modelId() == null ? name : m.modelId() ;
        if( id.isBlank() ) add( at + ".modelId", "is blank" ) ;
        String other = sent.putIfAbsent( m.gateway() + "\n" + id, name ) ;
        if( other != null ) add( at, "is the same model of the same gateway as " + other ) ;
        limits( at, m.maxParallel(), m.rpm(), m.rpd() ) ;
        if( m.contextTokens() != null ) range( at + ".contextTokens", m.contextTokens(), 256, 10_000_000 ) ;
        if( m.price() != null && ( isNegative( m.price().input() ) || isNegative( m.price().output() ) ) ) {
            add( at + ".price", "can't be negative" ) ;
        }
    }

    private void alias( CentralSetup setup, String alias, String name ) {
        String at = "aliases." + alias ;
        if( !alias.matches( MODEL_NAME ) ) add( at, "has a character that isn't allowed" ) ;
        if( setup.models().containsKey( alias ) ) add( at, "is also the name of a model" ) ;
        if( setup.aliases().containsKey( name ) ) add( at, "names another alias. It must name a model" ) ;
        else if( !setup.models().containsKey( name ) ) add( at, "names '" + name + "', which doesn't exist" ) ;
    }

    private void use( String name, ModelUse use, AppSetup app, CentralSetup central, Set<String> known ) {
        String at = "models." + name ;
        String model = central.resolve( name ) ;
        if( !central.models().containsKey( model ) ) add( at, "is neither a model nor an alias" ) ;
        if( !known.add( model ) ) add( at, "is there twice, once by another name" ) ;
        range( at + ".maxParallel", use.maxParallel(), 1, MAX_PARALLEL ) ;
        range( at + ".timeoutSeconds", use.timeoutSeconds(), 1, MAX_TIMEOUT ) ;
        range( at + ".retries", use.retries(), 0, 10 ) ;
        range( at + ".rpm", use.rpm(), 0, Integer.MAX_VALUE ) ;
        range( at + ".rpd", use.rpd(), 0, Integer.MAX_VALUE ) ;
        if( use.maxOutputTokens() != null ) range( at + ".maxOutputTokens", use.maxOutputTokens(), 1, 1_000_000 ) ;
        if( use.reasoningEffort() != null ) {
            if( !EFFORTS.contains( use.reasoningEffort() ) ) add( at + ".reasoningEffort", "must be low, medium or high" ) ;
            if( !use.reasoning() ) add( at + ".reasoningEffort", "needs reasoning to be on" ) ;
        }
        if( use.sampler() != null ) sampler( at + ".sampler", use.sampler() ) ;
        use.fallback().forEach( ( guard, list ) -> {
            String place = at + ".fallback." + guard ;
            if( !guard.equals( FailureKind.DEFAULT_GUARD ) && FailureKind.ofGuard( guard ).isEmpty() ) {
                add( place, "isn't a kind of failure" ) ;
            }
            models( place, list, app, central ) ;
            if( list != null && list.stream().anyMatch( m -> central.resolve( m ).equals( model ) ) ) {
                add( place, "names the model itself" ) ;
            }
            if( list != null && central.models().containsKey( model ) && mixes( Stream.concat( Stream.of( name ), list.stream() ), central ) ) {
                add( place, "mixes models for speech with models for text" ) ;
            }
        } ) ;
    }

    private void sampler( String at, Sampler s ) {
        number( at + ".temperature", s.temperature(), 0, 2 ) ;
        number( at + ".topP", s.topP(), 0, 1 ) ;
        number( at + ".presencePenalty", s.presencePenalty(), -2, 2 ) ;
        number( at + ".frequencyPenalty", s.frequencyPenalty(), -2, 2 ) ;
        number( at + ".repeatPenalty", s.repeatPenalty(), 0, 2 ) ;
        if( s.topK() != null ) range( at + ".topK", s.topK(), 1, 1000 ) ;
    }

    private void root( String name, Root root, AppSetup app, CentralSetup central, Bounds bounds ) {
        String at = "roots." + name ;
        if( !name.matches( NAME ) ) add( at, "can only have letters, digits, spaces, '.', '_' and '-'" ) ;
        range( at + ".cacheHours", root.cacheHours(), 0, 87_600 ) ;
        if( root.models().isEmpty() ) add( at + ".models", "needs at least one model" ) ;
        if( mixes( root.models().stream(), central ) ) add( at + ".models", "mixes models for speech with models for text" ) ;
        int before = problems.size() ;
        models( at + ".models", root.models(), app, central ) ;
        if( root.models().isEmpty() || problems.size() > before ) return ;
        if( root.models().stream().noneMatch( m -> Routes.whyUnusable( m, app, central, bounds, root ) == null ) ) {
            String first = root.models().getFirst() ;
            add( at, "has no model that can be used. " + first + ": " + Routes.whyUnusable( first, app, central, bounds, root ) ) ;
        }
    }

    private void models( String at, List<String> names, AppSetup app, CentralSetup central ) {
        if( names == null ) {
            add( at, "must be a list of models" ) ;
            return ;
        }
        Set<String> seen = new HashSet<>() ;
        for( String name : names ) {
            if( name == null || Routes.useOf( name, app, central ) == null ) {
                add( at, "names '" + name + "', which isn't among the models of the application" ) ;
            }
            else if( !seen.add( central.resolve( name ) ) ) add( at, "names '" + name + "' twice" ) ;
        }
    }

    /** One can't do the work of the other. */
    private static boolean mixes( Stream<String> names, CentralSetup central ) {
        return names.filter( Objects::nonNull ).map( central::resolve )
                    .filter( m -> central.models().containsKey( m ) && central.gateways().containsKey( central.models().get( m ).gateway() ) )
                    .map( m -> central.can( m, Needs.SPEECH ) ).distinct().count() > 1 ;
    }

    private void limits( String at, int parallel, int rpm, int rpd ) {
        range( at + ".maxParallel", parallel, 0, MAX_PARALLEL ) ;
        range( at + ".rpm", rpm, 0, Integer.MAX_VALUE ) ;
        range( at + ".rpd", rpd, 0, Integer.MAX_VALUE ) ;
    }

    private void range( String at, int value, int min, int max ) {
        if( value < min || value > max ) {
            add( at, max == Integer.MAX_VALUE ? "must be at least " + min : "must be from " + min + " to " + max ) ;
        }
    }

    private void number( String at, Double value, double min, double max ) {
        if( value != null && !( value >= min && value <= max ) ) add( at, "must be from " + min + " to " + max ) ;
    }

    private static boolean isNegative( BigDecimal n ) { return n != null && n.signum() < 0 ; }

    private static boolean isHttp( String url ) {
        try {
            URI uri = URI.create( url == null ? "" : url ) ;
            return uri.getHost() != null && uri.getUserInfo() == null && Set.of( "http", "https" ).contains( uri.getScheme() ) ;
        }
        catch( IllegalArgumentException e ) {
            return false ;
        }
    }

    private void add( String at, String problem ) { problems.add( at + " " + problem ) ; }
}
