package com.sandy.aster.aihub.service.provider;

import com.sandy.aster.aihub.service.provider.CallFailedException.Scope;
import com.sandy.aster.aihub.service.provider.Message.Image;
import com.sandy.aster.aihub.service.routing.FailureKind;
import com.sandy.aster.aihub.service.setup.AppSetup.Sampler;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** OpenRouter's chat completions. It can report an error inside a successful answer. */
@RequiredArgsConstructor
class OpenRouterProvider implements Provider {

    private static final String APP_NAME = "Aster" ;

    private final ObjectMapper mapper ;

    @Override public String path() { return "/chat/completions" ; }

    @Override
    public ObjectNode body( ModelCall call, Function<Image, String> images ) {
        ObjectNode body = mapper.createObjectNode() ;
        body.put( "model", call.modelId() ) ;
        // Asks for the cost
        body.putObject( "usage" ).put( "include", true ) ;
        ObjectNode reasoning = body.putObject( "reasoning" ) ;
        if( call.use().reasoningEffort() != null ) reasoning.put( "effort", call.use().reasoningEffort() ) ;
        else reasoning.put( "enabled", call.use().reasoning() ) ;
        if( call.use().maxOutputTokens() != null ) body.put( "max_tokens", call.use().maxOutputTokens() ) ;
        sampler( body, call.use().sampler() ) ;
        ArrayNode messages = body.putArray( "messages" ) ;
        for( int i = 0 ; i < call.messages().size() ; i++ ) {
            // What comes first is what requests have in common
            message( messages.addObject(), call.messages().get( i ), images, i == 0 && call.use().promptCaching() ) ;
        }
        if( call.schema() != null && call.use().schema() && call.model().schema() ) {
            ObjectNode format = body.putObject( "response_format" ) ;
            format.put( "type", "json_schema" ) ;
            format.putObject( "json_schema" ).put( "name", "reply" ).put( "strict", true ).set( "schema", call.schema() ) ;
        }
        return body ;
    }

    private void message( ObjectNode node, Message m, Function<Image, String> images, boolean cache ) {
        node.put( "role", m.role().name().toLowerCase( Locale.ROOT ) ) ;
        if( m.images().isEmpty() && !cache ) {
            node.put( "content", m.text() ) ;
            return ;
        }
        ArrayNode parts = node.putArray( "content" ) ;
        ObjectNode text = parts.addObject().put( "type", "text" ).put( "text", m.text() ) ;
        if( cache ) text.putObject( "cache_control" ).put( "type", "ephemeral" ) ;
        for( Image i : m.images() ) {
            parts.addObject().put( "type", "image_url" ).putObject( "image_url" )
                 .put( "url", "data:" + i.type() + ";base64," + images.apply( i ) ) ;
        }
    }

    private void sampler( ObjectNode body, Sampler s ) {
        if( s == null ) return ;
        if( s.temperature() != null ) body.put( "temperature", s.temperature() ) ;
        if( s.topK() != null ) body.put( "top_k", s.topK() ) ;
        if( s.topP() != null ) body.put( "top_p", s.topP() ) ;
        if( s.presencePenalty() != null ) body.put( "presence_penalty", s.presencePenalty() ) ;
        if( s.frequencyPenalty() != null ) body.put( "frequency_penalty", s.frequencyPenalty() ) ;
        if( s.repeatPenalty() != null ) body.put( "repetition_penalty", s.repeatPenalty() ) ;
    }

    @Override public Payload payload( ModelCall call ) { return Json.payload( mapper, body( call, Image::data ) ) ; }

    @Override
    public Map<String, String> headers( ModelCall call ) {
        return call.apiKey() == null ? Map.of( "X-Title", APP_NAME )
                                     : Map.of( "Authorization", "Bearer " + call.apiKey(), "X-Title", APP_NAME ) ;
    }

    @Override
    public Answer read( ModelCall call, RawReply reply ) throws CallFailedException {
        JsonNode body = Json.read( mapper, reply.body() ) ;
        Answer.Usage usage = usage( body ) ;
        JsonNode error = body.at( "/error" ) ;
        JsonNode choice = body.at( "/choices/0" ) ;
        if( !error.isObject() && choice.at( "/error" ).isObject() ) error = choice.at( "/error" ) ;
        if( reply.status() != 200 || error.isObject() ) {
            int code = Json.number( error, "/code" ) ;
            throw failure( code > 0 ? code : reply.status(), error, reply, usage ) ;
        }
        String text = Json.text( choice, "/message/content" ) ;
        switch( Json.text( choice, "/finish_reason" ) ) {
            case "length" -> throw CallFailedException.of( FailureKind.TRUNCATED, "The reply was cut off at the limit for its length", usage ) ;
            case "content_filter" -> throw CallFailedException.of( FailureKind.BAD_REPLY, "The provider's filter blocked the reply", usage ) ;
            case "error" -> throw CallFailedException.of( FailureKind.SERVER_ERROR, "The provider broke off the reply", usage ) ;
            default -> {}
        }
        if( text.isBlank() ) {
            String refusal = Json.text( choice, "/message/refusal" ) ;
            throw CallFailedException.of( FailureKind.BAD_REPLY, refusal.isBlank() ? "The reply was empty" : "The model refused", usage ) ;
        }
        String reasoning = Json.text( choice, "/message/reasoning" ) ;
        return new Answer( text, reasoning.isBlank() ? null : reasoning, usage ) ;
    }

    private CallFailedException failure( int code, JsonNode error, RawReply reply, Answer.Usage usage ) {
        String message = Json.text( error, "/message" ) ;
        String provider = Json.text( error, "/metadata/provider_name" ) ;
        String words = message.isBlank() ? "HTTP " + code : message + " (" + code + ")" ;
        return switch( code ) {
            case 429 -> rateLimit( message, provider, reply, error ) ;
            case 401 -> CallFailedException.forOperator( Scope.GATEWAY, "OpenRouter refused the key" ) ;
            case 402 -> CallFailedException.forOperator( Scope.TIER, "The credit at OpenRouter is used up" ) ;
            case 408, 504, 524 -> CallFailedException.of( FailureKind.TIMEOUT, words, usage ) ;
            default -> CallFailedException.of( code >= 500 ? FailureKind.SERVER_ERROR : FailureKind.OTHER, words, usage ) ;
        } ;
    }

    /** The account's own limits hold for every model of the tier. What a provider says holds only for its model. */
    private CallFailedException rateLimit( String message, String provider, RawReply reply, JsonNode error ) {
        Duration wait = Json.retryAfter( reply ) ;
        if( wait == null ) wait = untilReset( reply, error ) ;
        if( message.contains( "per-day" ) ) {
            return CallFailedException.rateLimit( Scope.TIER_FOR_THE_DAY, "OpenRouter's limit for the day is reached", wait ) ;
        }
        if( message.contains( "per-min" ) ) {
            return CallFailedException.rateLimit( Scope.TIER, "OpenRouter's limit for a minute is reached", wait ) ;
        }
        if( !provider.isBlank() ) return CallFailedException.rateLimit( Scope.MODEL, "Its provider is busy (" + provider + ")", wait ) ;
        return CallFailedException.rateLimit( Scope.TIER, "OpenRouter asks to wait", wait ) ;
    }

    private Duration untilReset( RawReply reply, JsonNode error ) {
        String reset = reply.header( "X-RateLimit-Reset" ).orElse( Json.text( error, "/metadata/headers/X-RateLimit-Reset" ) ) ;
        if( !reset.matches( "\\d{10,13}" ) ) return null ;
        long at = Long.parseLong( reset ) ;
        // Seconds or milliseconds: they don't say which
        if( reset.length() == 10 ) at *= 1000 ;
        long wait = at - System.currentTimeMillis() ;
        return wait > 0 ? Duration.ofMillis( wait ) : null ;
    }

    private Answer.Usage usage( JsonNode body ) {
        JsonNode u = body.at( "/usage" ) ;
        if( !u.isObject() ) return null ;
        return new Answer.Usage( Json.number( u, "/prompt_tokens" ), Json.number( u, "/prompt_tokens_details/cached_tokens" ),
                                 Json.number( u, "/completion_tokens" ), Json.number( u, "/completion_tokens_details/reasoning_tokens" ),
                                 u.at( "/cost" ).isNumber() ? u.at( "/cost" ).decimalValue() : null ) ;
    }
}
