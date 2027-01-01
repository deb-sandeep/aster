package com.sandy.aster.aihub.endpoints.rest.v1;

import com.sandy.aster.aihub.service.ask.JobView;
import com.sandy.aster.core.api.InvalidRequestException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Translates between OpenAI's format and the hub's own. */
@Component
@RequiredArgsConstructor
class OpenAiFormat {

    private static final Pattern DATA_URL = Pattern.compile( "data:(image/[a-z+.-]+);base64,(.*)", Pattern.DOTALL ) ;

    private final ObjectMapper mapper ;

    /** Settings that belong to the configuration, such as the temperature, are ignored. */
    ObjectNode toAsk( JsonNode body ) {
        if( body.path( "stream" ).asBoolean( false ) ) throw new InvalidRequestException( "'stream' isn't supported yet" ) ;
        if( body.hasNonNull( "tools" ) && !body.get( "tools" ).isEmpty() ) throw new InvalidRequestException( "'tools' aren't supported yet" ) ;
        if( body.path( "n" ).asInt( 1 ) != 1 ) throw new InvalidRequestException( "'n' can only be 1" ) ;
        ObjectNode ask = mapper.createObjectNode() ;
        ask.set( "root", body.path( "model" ).isString() ? body.get( "model" ) : null ) ;
        ArrayNode messages = ask.putArray( "messages" ) ;
        for( JsonNode m : body.path( "messages" ) ) message( messages.addObject(), m ) ;
        JsonNode format = body.path( "response_format" ) ;
        switch( format.path( "type" ).asString( "text" ) ) {
            case "text" -> {}
            case "json_schema" -> ask.set( "schema", format.at( "/json_schema/schema" ) ) ;
            case "json_object" -> ask.putObject( "schema" ).put( "type", "object" ) ;
            default -> throw new InvalidRequestException( "'response_format' has an unknown type" ) ;
        }
        return ask ;
    }

    private void message( ObjectNode to, JsonNode from ) {
        String role = from.path( "role" ).asString( "" ) ;
        to.put( "role", role.equals( "developer" ) ? "system" : role ) ;
        JsonNode content = from.path( "content" ) ;
        if( content.isString() ) {
            to.set( "text", content ) ;
            return ;
        }
        StringBuilder text = new StringBuilder() ;
        ArrayNode images = mapper.createArrayNode() ;
        for( JsonNode part : content ) {
            switch( part.path( "type" ).asString( "" ) ) {
                case "text" -> text.append( text.isEmpty() ? "" : "\n" ).append( part.path( "text" ).asString( "" ) ) ;
                case "image_url" -> {
                    Matcher url = DATA_URL.matcher( part.at( "/image_url/url" ).asString( "" ) ) ;
                    if( !url.matches() ) throw new InvalidRequestException( "An image must be a data URL. The hub loads nothing from the web" ) ;
                    images.addObject().put( "type", url.group( 1 ) ).put( "data", url.group( 2 ) ) ;
                }
                default -> throw new InvalidRequestException( "Only text and images are supported in 'content'" ) ;
            }
        }
        to.put( "text", text.toString() ) ;
        if( !images.isEmpty() ) to.set( "images", images ) ;
    }

    ObjectNode fromJob( JobView job, String root, long createdSeconds ) {
        ObjectNode body = mapper.createObjectNode() ;
        body.put( "id", "job-" + job.id() ) ;
        body.put( "object", "chat.completion" ) ;
        body.put( "created", createdSeconds ) ;
        body.put( "model", job.model() == null ? root : job.model() ) ;
        ObjectNode choice = body.putArray( "choices" ).addObject() ;
        choice.put( "index", 0 ).put( "finish_reason", "stop" ) ;
        choice.putObject( "message" ).put( "role", "assistant" ).put( "content", job.json() == null ? job.text() : mapper.writeValueAsString( job.json() ) ) ;
        if( job.tokens() != null ) {
            body.putObject( "usage" ).put( "prompt_tokens", job.tokens().in() ).put( "completion_tokens", job.tokens().out() )
                .put( "total_tokens", job.tokens().in() + job.tokens().out() ) ;
        }
        return body ;
    }

    ObjectNode error( HttpStatus status, String message ) {
        ObjectNode body = mapper.createObjectNode() ;
        body.putObject( "error" ).put( "message", message ).put( "type", status.is4xxClientError() ? "invalid_request_error" : "server_error" )
            .put( "code", status.value() ) ;
        return body ;
    }

    void writeError( HttpServletResponse response, HttpStatus status, String message ) throws IOException {
        response.setStatus( status.value() ) ;
        response.setContentType( MediaType.APPLICATION_JSON_VALUE ) ;
        response.getOutputStream().write( mapper.writeValueAsString( error( status, message ) ).getBytes( StandardCharsets.UTF_8 ) ) ;
    }
}
