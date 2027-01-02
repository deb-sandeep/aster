package com.sandy.aster.aihub.service.provider;

import com.sandy.aster.aihub.service.provider.CallFailedException.Scope;
import com.sandy.aster.aihub.service.provider.Message.Image;
import com.sandy.aster.aihub.service.provider.Message.Role;
import com.sandy.aster.aihub.service.routing.FailureKind;
import com.sandy.aster.aihub.service.setup.AppSetup.ModelUse;
import com.sandy.aster.aihub.service.setup.CentralSetup.Gateway;
import com.sandy.aster.aihub.service.setup.CentralSetup.GatewayType;
import com.sandy.aster.aihub.service.setup.CentralSetup.Model;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/** Talks to a stand-in for both kinds of gateway. */
class ModelClientTest {

    private final ObjectMapper mapper = JsonMapper.builder().build() ;
    private final ModelClient client = new ModelClient( mapper ) ;
    private HttpServer server ;

    private int status = 200 ;
    private String reply = "{}" ;
    private long delayMs ;
    private Map<String, String> replyHeaders = Map.of() ;
    private volatile String path, authorization ;
    private volatile JsonNode asked ;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create( new InetSocketAddress( "127.0.0.1", 0 ), 0 ) ;
        server.setExecutor( Executors.newVirtualThreadPerTaskExecutor() ) ;
        server.createContext( "/", x -> {
            path = x.getRequestURI().getPath() ;
            authorization = x.getRequestHeaders().getFirst( "Authorization" ) ;
            byte[] body = x.getRequestBody().readAllBytes() ;
            asked = path.endsWith( "/inference" ) ? null : mapper.readTree( body ) ;
            replyHeaders.forEach( x.getResponseHeaders()::add ) ;
            byte[] bytes = reply.getBytes( StandardCharsets.UTF_8 ) ;
            // The headers at once, and the rest later, as OpenRouter does
            x.sendResponseHeaders( status, bytes.length ) ;
            x.getResponseBody().flush() ;
            try { Thread.sleep( delayMs ) ; } catch( InterruptedException e ) { return ; }
            x.getResponseBody().write( bytes ) ;
            x.close() ;
        } ) ;
        server.start() ;
    }

    @AfterEach void stop() { server.stop( 0 ) ; }

    private ModelCall call( GatewayType type, int port ) {
        Gateway gateway = new Gateway( type, "http://127.0.0.1:" + port + "/base/", true, false, 2, 60, 0, 0, 0 ) ;
        Model model = new Model( "g", null, null, true, false, 0, 0, 0, 8192, null, true, true ) ;
        ModelUse use = new ModelUse( true, 1, 1, 0, false, null, 100, null, true, false, 0, 0, Map.of() ) ;
        return new ModelCall( gateway, "secret-key", model, "m:1", use,
                List.of( new Message( Role.SYSTEM, "Be brief", null ),
                         new Message( Role.USER, "What?", List.of( new Image( "image/png", "abc", "QUJD" ) ) ) ),
                mapper.readTree( "{\"type\":\"object\"}" ), null ) ;
    }

    private Answer ask( GatewayType type ) throws Exception {
        ModelCall call = call( type, server.getAddress().getPort() ) ;
        return client.read( call, client.await( call, client.start( call ) ) ) ;
    }

    private CallFailedException failure( GatewayType type ) {
        return catchThrowableOfType( CallFailedException.class, () -> ask( type ) ) ;
    }

    @Test
    void ollama() throws Exception {
        reply = """
                { "message": { "role": "assistant", "content": "Yes" }, "done_reason": "stop", "prompt_eval_count": 12, "eval_count": 3 }""" ;
        Answer a = ask( GatewayType.OLLAMA ) ;
        assertThat( a ).isEqualTo( new Answer( "Yes", null, new Answer.Usage( 12, 0, 3, 0, null ) ) ) ;
        assertThat( path ).isEqualTo( "/base/api/chat" ) ;
        assertThat( authorization ).isNull() ;
        assertThat( asked.at( "/messages/1/images/0" ).stringValue() ).isEqualTo( "QUJD" ) ;
        assertThat( asked.at( "/options/num_ctx" ).intValue() ).isEqualTo( 8192 ) ;
        assertThat( asked.at( "/format/type" ).stringValue() ).isEqualTo( "object" ) ;
    }

    @Test
    void openRouter() throws Exception {
        reply = """
                { "choices": [ { "finish_reason": "stop", "message": { "content": "Yes", "reasoning": "Hm" } } ],
                  "usage": { "prompt_tokens": 12, "completion_tokens": 3, "cost": 0.00031, "prompt_tokens_details": { "cached_tokens": 8 } } }""" ;
        Answer a = ask( GatewayType.OPENROUTER ) ;
        assertThat( a.reasoning() ).isEqualTo( "Hm" ) ;
        assertThat( a.usage().cached() ).isEqualTo( 8 ) ;
        assertThat( a.usage().cost() ).isEqualByComparingTo( "0.00031" ) ;
        assertThat( path ).isEqualTo( "/base/chat/completions" ) ;
        assertThat( authorization ).isEqualTo( "Bearer secret-key" ) ;
        assertThat( asked.at( "/messages/1/content/1/image_url/url" ).stringValue() ).isEqualTo( "data:image/png;base64,QUJD" ) ;
        assertThat( asked.at( "/response_format/json_schema/strict" ).booleanValue() ).isTrue() ;
    }

    @Test
    void theAuditGetsNeitherKeysNorImages() {
        for( GatewayType type : List.of( GatewayType.OLLAMA, GatewayType.OPENROUTER ) ) {
            assertThat( client.describe( call( type, 1 ) ) ).contains( "sha256:abc" ).doesNotContain( "QUJD", "secret-key" ) ;
        }
        assertThat( client.describe( speech() ) ).contains( "sha256:def", "moles" ).doesNotContain( "secret-key" ) ;
    }

    private ModelCall speech() {
        ModelCall c = call( GatewayType.WHISPER, server.getAddress().getPort() ) ;
        return new ModelCall( c.gateway(), null, c.model(), c.modelId(), c.use(), List.of(), null,
                              new Recording( "audio/wav", "def", new byte[] { 1, 2 }, "moles", null ) ) ;
    }

    @Test
    void whisper() throws Exception {
        reply = "{ \"text\": \" One\\n two.\\n\", \"duration\": 2.5 }" ;
        assertThat( client.read( speech(), client.await( speech(), client.start( speech() ) ) ) )
                .isEqualTo( new Answer( "One two.", null, Answer.Usage.ofSpeech( 2500 ) ) ) ;
        assertThat( path ).isEqualTo( "/base/inference" ) ;
        status = 500 ;
        reply = "{ \"error\": \"FFmpeg conversion failed.\" }" ;
        ModelCall call = speech() ;
        CallFailedException e = catchThrowableOfType( CallFailedException.class, () -> client.read( call, client.await( call, client.start( call ) ) ) ) ;
        // It would fail again
        assertThat( e.getKind() ).isEqualTo( FailureKind.OTHER ) ;
    }

    @Test
    void knowsWhatARateLimitIsFor() {
        status = 429 ;
        replyHeaders = Map.of( "Retry-After", "7" ) ;
        reply = "{ \"error\": { \"code\": 429, \"message\": \"Rate limit exceeded: free-models-per-day\" } }" ;
        assertThat( failure( GatewayType.OPENROUTER ).getScope() ).isEqualTo( Scope.TIER_FOR_THE_DAY ) ;
        reply = "{ \"error\": { \"code\": 429, \"message\": \"busy\", \"metadata\": { \"provider_name\": \"X\" } } }" ;
        CallFailedException e = failure( GatewayType.OPENROUTER ) ;
        assertThat( e.getScope() ).isEqualTo( Scope.MODEL ) ;
        assertThat( e.getRetryAfter() ).isEqualTo( Duration.ofSeconds( 7 ) ) ;
        assertThat( failure( GatewayType.OLLAMA ).getKind() ).isEqualTo( FailureKind.RATE_LIMITED_RPM ) ;
    }

    @Test
    void findsErrorsInsideASuccess() {
        reply = "{ \"error\": { \"code\": 502, \"message\": \"upstream\" } }" ;
        assertThat( failure( GatewayType.OPENROUTER ).getKind() ).isEqualTo( FailureKind.SERVER_ERROR ) ;
        reply = "{ \"choices\": [ { \"finish_reason\": \"length\", \"message\": { \"content\": \"Ye\" } } ] }" ;
        assertThat( failure( GatewayType.OPENROUTER ).getKind() ).isEqualTo( FailureKind.TRUNCATED ) ;
        reply = "<html>" ;
        assertThat( failure( GatewayType.OPENROUTER ).getKind() ).isEqualTo( FailureKind.BAD_REPLY ) ;
        assertThat( failure( GatewayType.OLLAMA ).getKind() ).isEqualTo( FailureKind.BAD_REPLY ) ;
    }

    @Test
    void aWrongKeyIsForTheOperator() {
        status = 401 ;
        assertThat( failure( GatewayType.OPENROUTER ).isNeedsOperator() ).isTrue() ;
    }

    @Test
    void theTimeLimitCoversTheWholeReply() {
        reply = "{\"message\":{\"content\":\"late\"}}" ;
        delayMs = 3000 ;
        assertThat( failure( GatewayType.OLLAMA ).getKind() ).isEqualTo( FailureKind.TIMEOUT ) ;
    }

    @Test
    void nobodyThere() {
        int port = server.getAddress().getPort() ;
        server.stop( 0 ) ;
        ModelCall call = call( GatewayType.OLLAMA, port ) ;
        CallFailedException e = catchThrowableOfType( CallFailedException.class, () -> client.await( call, client.start( call ) ) ) ;
        assertThat( e.getKind() ).isEqualTo( FailureKind.UNREACHABLE ) ;
    }

    @Test
    void canBeTerminated() {
        delayMs = 3000 ;
        reply = "{}" ;
        ModelCall call = call( GatewayType.OLLAMA, server.getAddress().getPort() ) ;
        var exchange = client.start( call ) ;
        exchange.cancel( true ) ;
        CallFailedException e = catchThrowableOfType( CallFailedException.class, () -> client.await( call, exchange ) ) ;
        assertThat( e ).hasMessage( "Terminated by an operator" ) ;
    }
}
