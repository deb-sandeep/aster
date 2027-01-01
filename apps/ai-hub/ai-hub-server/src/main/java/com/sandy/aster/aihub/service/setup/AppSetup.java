package com.sandy.aster.aihub.service.setup;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** How the requests of one application are routed. Names of models can be aliases. */
public record AppSetup( Map<String, Root> roots, Map<String, ModelUse> models ) {

    /** @param cacheHours How long an answer is good for the same request. 0 for never */
    public record Root( List<String> models, boolean localOnly, int cacheHours ) {
        public Root { models = models == null ? List.of() : List.copyOf( models ) ; }
    }

    /** What is null is left to the model. */
    public record Sampler( Double temperature, Integer topK, Double topP, Double presencePenalty, Double frequencyPenalty,
                           Double repeatPenalty ) {}

    /** @param fallback Models for each kind of failure, and for 'default' */
    public record ModelUse( boolean enabled, int maxParallel, int timeoutSeconds, int retries, boolean reasoning,
                            String reasoningEffort, Integer maxOutputTokens, Sampler sampler, boolean schema,
                            boolean promptCaching, int rpm, int rpd, Map<String, List<String>> fallback ) {
        public ModelUse { fallback = fallback == null ? Map.of() : new LinkedHashMap<>( fallback ) ; }
    }

    public AppSetup {
        roots = roots == null ? Map.of() : new LinkedHashMap<>( roots ) ;
        models = models == null ? Map.of() : new LinkedHashMap<>( models ) ;
    }
}
