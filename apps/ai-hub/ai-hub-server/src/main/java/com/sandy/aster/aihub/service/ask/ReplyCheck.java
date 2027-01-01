package com.sandy.aster.aihub.service.ask;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.sandy.aster.core.api.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Holds replies to the caller's JSON schema. */
@Component
@RequiredArgsConstructor
public class ReplyCheck {

    private static final Pattern FENCE = Pattern.compile( "\\A\\s*```[a-zA-Z]*\\s*\\n(.*?)\\n?\\s*```\\s*\\z", Pattern.DOTALL ) ;

    /** @param problem Null if the reply follows the schema */
    public record Checked( JsonNode json, String problem ) {}

    private final ObjectMapper mapper ;
    private final SchemaRegistry registry = SchemaRegistry.withDefaultDialect( SpecificationVersion.DRAFT_2020_12 ) ;

    void checkSchema( JsonNode schema ) {
        if( !schema.isObject() ) throw new InvalidRequestException( "'schema' must be an object" ) ;
        onlyLocal( schema ) ;
        try {
            compile( schema ).validate( "{}", InputFormat.JSON ) ;
        }
        catch( RuntimeException e ) {
            throw new InvalidRequestException( "'schema' isn't a JSON schema: " + e.getMessage() ) ;
        }
    }

    public Checked check( JsonNode schema, String reply ) {
        // Some models wrap JSON as in a chat
        Matcher fenced = FENCE.matcher( reply ) ;
        String text = fenced.matches() ? fenced.group( 1 ) : reply ;
        JsonNode json ;
        try {
            json = mapper.readTree( text ) ;
        }
        catch( JacksonException e ) {
            return new Checked( null, "The reply isn't JSON" ) ;
        }
        if( json == null || json.isMissingNode() ) return new Checked( null, "The reply isn't JSON" ) ;
        List<Error> errors = compile( schema ).validate( json ) ;
        return errors.isEmpty() ? new Checked( json, null )
                                : new Checked( null, "The reply doesn't follow the schema: " + errors.getFirst() ) ;
    }

    private Schema compile( JsonNode schema ) { return registry.getSchema( schema ) ; }

    /** The hub fetches nothing that a caller names. */
    private static void onlyLocal( JsonNode node ) {
        if( node.isObject() ) {
            for( String name : List.of( "$ref", "$dynamicRef" ) ) {
                JsonNode ref = node.get( name ) ;
                if( ref != null && ref.isString() && !ref.stringValue().startsWith( "#" ) ) {
                    throw new InvalidRequestException( "'schema' can only refer to parts of itself" ) ;
                }
            }
            JsonNode dialect = node.get( "$schema" ) ;
            if( dialect != null && dialect.isString() && !dialect.stringValue().matches( "https?://json-schema\\.org/[a-z0-9/-]+#?" ) ) {
                throw new InvalidRequestException( "'schema' names an unknown dialect" ) ;
            }
        }
        node.forEach( ReplyCheck::onlyLocal ) ;
    }
}
