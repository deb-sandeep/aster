package com.sandy.aster.aihub.service.ask;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;

/**
 * What an application sees of its job. Fields without a value are left out.
 *
 * @param json Only with a schema
 */
@JsonInclude( JsonInclude.Include.NON_NULL )
public record JobView( long id, String state, String text, JsonNode json, String model, String tier, Integer attempts, Boolean fromCache,
                       Tokens tokens, BigDecimal cost, Long elapsedMs, Failure failure, String note ) {

    public record Tokens( int in, int cached, int out, int reasoning ) {}

    public record Failure( String kind, String reason ) {}

    public static JobView open( long id, String state ) {
        return new JobView( id, state, null, null, null, null, null, null, null, null, null, null, null ) ;
    }
}
