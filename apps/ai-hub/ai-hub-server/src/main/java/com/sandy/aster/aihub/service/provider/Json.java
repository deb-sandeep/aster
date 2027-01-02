package com.sandy.aster.aihub.service.provider;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

/** Reads what other systems send, which can be anything, without ever failing. */
final class Json {

    private Json() {}

    static JsonNode read( ObjectMapper mapper, String text ) {
        try {
            JsonNode node = mapper.readTree( text == null ? "" : text ) ;
            return node == null ? mapper.createObjectNode() : node ;
        }
        catch( JacksonException e ) {
            return mapper.createObjectNode() ;
        }
    }

    static Payload payload( ObjectMapper mapper, JsonNode body ) { return new Payload( "application/json", mapper.writeValueAsBytes( body ) ) ; }

    static String text( JsonNode node, String path ) {
        JsonNode value = node.at( path ) ;
        return value.isString() ? value.stringValue() : "" ;
    }

    static int number( JsonNode node, String path ) {
        JsonNode value = node.at( path ) ;
        return value.isNumber() ? (int)value.doubleValue() : 0 ;
    }

    static Duration retryAfter( RawReply reply ) {
        return reply.header( "Retry-After" ).map( String::strip ).filter( v -> v.matches( "\\d{1,7}" ) )
                    .map( v -> Duration.ofSeconds( Long.parseLong( v ) ) ).orElse( null ) ;
    }
}
