package com.sandy.aster.aihub.service.provider;

import com.sandy.aster.aihub.service.provider.Message.Image;
import com.sandy.aster.aihub.service.routing.FailureKind;
import com.sandy.aster.aihub.service.setup.CentralSetup.Gateway;
import com.sandy.aster.aihub.service.setup.CentralSetup.GatewayType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.channels.UnresolvedAddressException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Sends requests to models. */
@Component
public class ModelClient {

    private final ObjectMapper mapper ;
    private final Map<GatewayType, Provider> providers ;
    // One for each time limit for connecting, since a client has only one
    private final Map<Integer, HttpClient> clients = new ConcurrentHashMap<>() ;

    public ModelClient( ObjectMapper mapper ) {
        this.mapper = mapper ;
        this.providers = Map.of( GatewayType.OLLAMA, new OllamaProvider( mapper ),
                                 GatewayType.OPENROUTER, new OpenRouterProvider( mapper ),
                                 GatewayType.WHISPER, new WhisperProvider( mapper ) ) ;
    }

    /** What will be sent, with hashes for images and without the key. */
    public String describe( ModelCall call ) {
        return mapper.writeValueAsString( providers.get( call.gateway().type() ).body( call, i -> "sha256:" + i.hash() ) ) ;
    }

    /** Begins to send. Cancelling what it returns breaks off the connection. */
    public CompletableFuture<HttpResponse<String>> start( ModelCall call ) {
        Provider provider = providers.get( call.gateway().type() ) ;
        Payload payload = provider.payload( call ) ;
        HttpRequest.Builder request = HttpRequest.newBuilder( URI.create( root( call.gateway() ) + provider.path() ) )
                .header( "Content-Type", payload.contentType() )
                .POST( HttpRequest.BodyPublishers.ofByteArray( payload.bytes() ) ) ;
        provider.headers( call ).forEach( request::header ) ;
        return clientFor( call.gateway() ).sendAsync( request.build(), HttpResponse.BodyHandlers.ofString() ) ;
    }

    /** Waits for the complete reply. A time limit of the request itself would only count until its headers. */
    public RawReply await( ModelCall call, CompletableFuture<HttpResponse<String>> exchange )
            throws CallFailedException, InterruptedException {
        try {
            HttpResponse<String> r = exchange.get( call.use().timeoutSeconds(), TimeUnit.SECONDS ) ;
            return new RawReply( r.statusCode(), r.headers().map(), r.body() ) ;
        }
        catch( TimeoutException e ) {
            exchange.cancel( true ) ;
            throw CallFailedException.of( FailureKind.TIMEOUT, "No complete reply in " + call.use().timeoutSeconds() + " seconds" ) ;
        }
        catch( CancellationException e ) {
            throw CallFailedException.of( FailureKind.TIMEOUT, "Terminated by an operator" ) ;
        }
        catch( InterruptedException e ) {
            exchange.cancel( true ) ;
            throw e ;
        }
        catch( ExecutionException e ) {
            throw failure( e.getCause() ) ;
        }
    }

    /** The hub itself failed. The log has the reason. */
    public CallFailedException hubError() { return CallFailedException.of( FailureKind.OTHER, "The hub failed to send it" ) ; }

    /** A reply that the caller's schema doesn't allow. */
    public CallFailedException badReply( String problem, Answer.Usage usage ) {
        return CallFailedException.of( FailureKind.BAD_REPLY, problem, usage ) ;
    }

    public Answer read( ModelCall call, RawReply reply ) throws CallFailedException {
        return providers.get( call.gateway().type() ).read( call, reply ) ;
    }

    /**
     * Asks a gateway what it has, which also tells whether it is there.
     *
     * @return IDs of its models. None for Whisper, which has one without a name
     */
    public List<String> models( Gateway gateway, String apiKey ) throws IOException, InterruptedException {
        boolean ollama = gateway.type() == GatewayType.OLLAMA ;
        boolean whisper = gateway.type() == GatewayType.WHISPER ;
        HttpRequest.Builder request = HttpRequest.newBuilder( URI.create( root( gateway ) + ( whisper ? "/health" : ollama ? "/api/tags" : "/models" ) ) )
                .timeout( Duration.ofSeconds( 20 ) ) ;
        if( apiKey != null ) request.header( "Authorization", "Bearer " + apiKey ) ;
        HttpResponse<String> reply = clientFor( gateway ).send( request.build(), HttpResponse.BodyHandlers.ofString() ) ;
        if( reply.statusCode() != 200 ) throw new IOException( "HTTP " + reply.statusCode() ) ;
        if( whisper ) return List.of() ;
        JsonNode body = Json.read( mapper, reply.body() ) ;
        return body.at( ollama ? "/models" : "/data" ).valueStream().map( m -> Json.text( m, ollama ? "/name" : "/id" ) )
                   .filter( id -> !id.isBlank() ).sorted().toList() ;
    }

    private static String root( Gateway gateway ) { return gateway.url().replaceAll( "/+$", "" ) ; }

    private HttpClient clientFor( Gateway gateway ) {
        return clients.computeIfAbsent( gateway.connectTimeoutSeconds(), s -> HttpClient.newBuilder()
                .version( HttpClient.Version.HTTP_1_1 ).connectTimeout( Duration.ofSeconds( s ) ).build() ) ;
    }

    private static CallFailedException failure( Throwable cause ) {
        for( Throwable t = cause ; t != null ; t = t.getCause() ) {
            if( t instanceof ConnectException || t instanceof HttpConnectTimeoutException || t instanceof UnknownHostException
                || t instanceof UnresolvedAddressException ) {
                return CallFailedException.of( FailureKind.UNREACHABLE, "The gateway can't be reached" ) ;
            }
        }
        // It was reached, and then hung up
        return CallFailedException.of( cause instanceof IOException ? FailureKind.SERVER_ERROR : FailureKind.OTHER,
                                       "The connection failed: " + cause.getClass().getSimpleName() ) ;
    }
}
