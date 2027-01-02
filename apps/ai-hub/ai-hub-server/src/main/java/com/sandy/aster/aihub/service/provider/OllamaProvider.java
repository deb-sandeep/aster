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

import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

@RequiredArgsConstructor
class OllamaProvider implements Provider {

    private final ObjectMapper mapper ;

    @Override public String path() { return "/api/chat" ; }

    @Override
    public ObjectNode body( ModelCall call, Function<Image, String> images ) {
        ObjectNode body = mapper.createObjectNode() ;
        body.put( "model", call.modelId() ) ;
        body.put( "stream", false ) ;
        body.put( "think", call.use().reasoning() ) ;
        ArrayNode messages = body.putArray( "messages" ) ;
        for( Message m : call.messages() ) {
            ObjectNode node = messages.addObject() ;
            node.put( "role", m.role().name().toLowerCase( Locale.ROOT ) ) ;
            node.put( "content", m.text() ) ;
            if( m.images().isEmpty() ) continue ;
            ArrayNode list = node.putArray( "images" ) ;
            m.images().forEach( i -> list.add( images.apply( i ) ) ) ;
        }
        if( call.schema() != null && call.use().schema() && call.model().schema() ) body.set( "format", call.schema() ) ;
        ObjectNode options = options( call ) ;
        if( !options.isEmpty() ) body.set( "options", options ) ;
        return body ;
    }

    private ObjectNode options( ModelCall call ) {
        ObjectNode o = mapper.createObjectNode() ;
        // Left out, the server cuts long prompts at its own limit without a word
        if( call.model().contextTokens() != null ) o.put( "num_ctx", call.model().contextTokens() ) ;
        if( call.use().maxOutputTokens() != null ) o.put( "num_predict", call.use().maxOutputTokens() ) ;
        Sampler s = call.use().sampler() ;
        if( s == null ) return o ;
        if( s.temperature() != null ) o.put( "temperature", s.temperature() ) ;
        if( s.topK() != null ) o.put( "top_k", s.topK() ) ;
        if( s.topP() != null ) o.put( "top_p", s.topP() ) ;
        if( s.presencePenalty() != null ) o.put( "presence_penalty", s.presencePenalty() ) ;
        if( s.frequencyPenalty() != null ) o.put( "frequency_penalty", s.frequencyPenalty() ) ;
        if( s.repeatPenalty() != null ) o.put( "repeat_penalty", s.repeatPenalty() ) ;
        return o ;
    }

    @Override public Payload payload( ModelCall call ) { return Json.payload( mapper, body( call, Image::data ) ) ; }

    @Override public Map<String, String> headers( ModelCall call ) { return Map.of() ; }

    @Override
    public Answer read( ModelCall call, RawReply reply ) throws CallFailedException {
        JsonNode body = Json.read( mapper, reply.body() ) ;
        String error = Json.text( body, "/error" ) ;
        if( reply.status() == 429 ) {
            throw CallFailedException.rateLimit( Scope.MODEL, "The server is overloaded", Json.retryAfter( reply ) ) ;
        }
        if( reply.status() == 404 ) throw CallFailedException.forOperator( Scope.MODEL, "The model isn't installed on the server" ) ;
        if( reply.status() != 200 ) {
            throw CallFailedException.of( reply.status() >= 500 ? FailureKind.SERVER_ERROR : FailureKind.OTHER,
                                          "HTTP " + reply.status() + ( error.isEmpty() ? "" : ": " + error ) ) ;
        }
        Answer.Usage usage = new Answer.Usage( Json.number( body, "/prompt_eval_count" ), 0, Json.number( body, "/eval_count" ), 0, null ) ;
        String text = Json.text( body, "/message/content" ) ;
        if( Json.text( body, "/done_reason" ).equals( "length" ) ) {
            throw CallFailedException.of( FailureKind.TRUNCATED, "The reply was cut off at the limit for its length", usage ) ;
        }
        if( text.isBlank() ) throw CallFailedException.of( FailureKind.BAD_REPLY, "The reply was empty", usage ) ;
        String thinking = Json.text( body, "/message/thinking" ) ;
        return new Answer( text, thinking.isBlank() ? null : thinking, usage ) ;
    }
}
