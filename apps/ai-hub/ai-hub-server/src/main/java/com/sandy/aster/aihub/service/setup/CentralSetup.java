package com.sandy.aster.aihub.service.setup;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.sandy.aster.aihub.service.setup.Tier.*;

/**
 * Where models are hosted, and what their providers allow. Limits of 0 mean
 * none.
 *
 * @param aliases Names that outlive a model. Applications may use them wherever they name one
 */
public record CentralSetup( Map<String, Gateway> gateways, Map<String, Model> models, Map<String, String> aliases ) {

    public enum GatewayType {
        OLLAMA, OPENROUTER,
        /** Writes speech down, and does nothing else. */
        WHISPER
    }

    /** @param cloud Requests leave the house */
    public record Gateway( GatewayType type, String url, boolean enabled, boolean cloud, int connectTimeoutSeconds,
                           int cooldownSeconds, int maxParallel, int rpm, int rpd ) {}

    /** In dollars for a million tokens. */
    public record Price( BigDecimal input, BigDecimal output ) {
        public boolean costsNothing() { return isZero( input ) && isZero( output ) ; }
        private static boolean isZero( BigDecimal n ) { return n == null || n.signum() == 0 ; }
    }

    /**
     * @param modelId What the gateway calls it. Null if that is its name here
     * @param cloud   True if it runs elsewhere, although its gateway is local
     * @param images  It can read images
     * @param schema  It can be held to a JSON schema
     */
    public record Model( String gateway, String modelId, String displayName, boolean enabled, boolean cloud, int maxParallel,
                         int rpm, int rpd, Integer contextTokens, Price price, boolean images, boolean schema ) {}

    public CentralSetup {
        gateways = gateways == null ? Map.of() : new LinkedHashMap<>( gateways ) ;
        models = models == null ? Map.of() : new LinkedHashMap<>( models ) ;
        aliases = aliases == null ? Map.of() : new LinkedHashMap<>( aliases ) ;
    }

    public static CentralSetup empty() { return new CentralSetup( null, null, null ) ; }

    /** The model an alias stands for, or else the name itself. */
    public String resolve( String name ) { return aliases.getOrDefault( name, name ) ; }

    /** Whether a model can do what a request needs. */
    public boolean can( String name, Needs needs ) {
        Model model = models.get( name ) ;
        boolean isSpeech = gateways.get( model.gateway() ).type() == GatewayType.WHISPER ;
        return switch( needs ) {
            case TEXT -> !isSpeech ;
            case IMAGES -> !isSpeech && model.images() ;
            case SPEECH -> isSpeech ;
        } ;
    }

    public Tier tierOf( String name ) {
        Model model = models.get( name ) ;
        if( !model.cloud() && !gateways.get( model.gateway() ).cloud() ) return LOCAL ;
        // A cloud model without a price counts as paid, which is the safe side
        return model.price() != null && model.price().costsNothing() ? Tier.FREE : Tier.PAID ;
    }
}
