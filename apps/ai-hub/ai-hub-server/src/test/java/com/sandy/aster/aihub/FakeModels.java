package com.sandy.aster.aihub;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Stands in for an Ollama server, for OpenRouter and for Whisper. What a model does is set for each by its ID. */
final class FakeModels {

    /** @param text What it answers. Null for an error */
    record Behaviour( int status, String text, long delayMs, double cost ) {
        static Behaviour says( String text ) { return new Behaviour( 200, text, 0, 0 ) ; }
        static Behaviour fails( int status ) { return new Behaviour( status, null, 0, 0 ) ; }
        Behaviour after( long ms ) { return new Behaviour( status, text, ms, cost ) ; }
        Behaviour costing( double dollars ) { return new Behaviour( status, text, delayMs, dollars ) ; }
    }

    final Map<String, Behaviour> models = new ConcurrentHashMap<>() ;
    final List<String> asked = new CopyOnWriteArrayList<>() ;
    final List<JsonNode> bodies = new CopyOnWriteArrayList<>() ;
    /** What Whisper got. */
    final List<String> forms = new CopyOnWriteArrayList<>() ;
    volatile String authorization ;

    private final ObjectMapper mapper = JsonMapper.builder().build() ;
    private final HttpServer server ;

    FakeModels() throws Exception {
        server = HttpServer.create( new InetSocketAddress( "127.0.0.1", 0 ), 0 ) ;
        server.setExecutor( Executors.newVirtualThreadPerTaskExecutor() ) ;
        server.createContext( "/", x -> {
            JsonNode body = mapper.readTree( x.getRequestBody().readAllBytes() ) ;
            String model = body.path( "model" ).asString( "" ) ;
            boolean ollama = x.getRequestURI().getPath().equals( "/api/chat" ) ;
            if( !ollama ) authorization = x.getRequestHeaders().getFirst( "Authorization" ) ;
            asked.add( model ) ;
            bodies.add( body ) ;
            Behaviour b = models.getOrDefault( model, Behaviour.says( "Hello from " + model ) ) ;
            try { Thread.sleep( b.delayMs() ) ; } catch( InterruptedException e ) { return ; }
            byte[] reply = mapper.writeValueAsString( ollama ? ollama( b ) : openRouter( b ) ).getBytes( StandardCharsets.UTF_8 ) ;
            x.sendResponseHeaders( b.status(), reply.length ) ;
            x.getResponseBody().write( reply ) ;
            x.close() ;
        } ) ;
        server.createContext( "/inference", x -> {
            String form = new String( x.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1 ) ;
            asked.add( "whisper" ) ;
            forms.add( form ) ;
            // One word for each second, as somebody would speak slowly
            double seconds = form.substring( form.indexOf( "RIFF" ), form.lastIndexOf( "\r\n--" ) ).length() / 32000.0 ;
            ObjectNode n = mapper.createObjectNode() ;
            if( models.containsKey( "whisper" ) ) n.put( "error", "broken" ) ;
            else n.put( "text", IntStream.rangeClosed( 1, (int)seconds ).mapToObj( i -> " word" + i ).collect( Collectors.joining( "\n" ) ) + "\n" ).put( "duration", seconds ) ;
            byte[] reply = mapper.writeValueAsBytes( n ) ;
            x.sendResponseHeaders( models.containsKey( "whisper" ) ? models.get( "whisper" ).status() : 200, reply.length ) ;
            x.getResponseBody().write( reply ) ;
            x.close() ;
        } ) ;
        server.createContext( "/health", x -> {
            x.sendResponseHeaders( 200, -1 ) ;
            x.close() ;
        } ) ;
        server.start() ;
    }

    String url() { return "http://127.0.0.1:" + server.getAddress().getPort() ; }

    void stop() { server.stop( 0 ) ; }

    void reset() {
        models.clear() ;
        asked.clear() ;
        bodies.clear() ;
        forms.clear() ;
    }

    private ObjectNode ollama( Behaviour b ) {
        ObjectNode n = mapper.createObjectNode() ;
        if( b.text() == null ) return n.put( "error", "broken" ) ;
        n.putObject( "message" ).put( "role", "assistant" ).put( "content", b.text() ) ;
        return n.put( "done_reason", "stop" ).put( "prompt_eval_count", 100 ).put( "eval_count", 10 ) ;
    }

    private ObjectNode openRouter( Behaviour b ) {
        ObjectNode n = mapper.createObjectNode() ;
        if( b.text() == null ) {
            n.putObject( "error" ).put( "code", b.status() ).put( "message", b.status() == 429 ? "Rate limit exceeded: free-models-per-day" : "broken" ) ;
            return n ;
        }
        ObjectNode choice = n.putArray( "choices" ).addObject() ;
        choice.put( "finish_reason", "stop" ).putObject( "message" ).put( "content", b.text() ) ;
        n.putObject( "usage" ).put( "prompt_tokens", 100 ).put( "completion_tokens", 10 ).put( "cost", b.cost() ) ;
        return n ;
    }
}
