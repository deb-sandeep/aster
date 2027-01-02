package com.sandy.aster.aihub;

import com.sandy.aster.aihub.FakeModels.Behaviour;
import com.sandy.aster.aihub.service.audit.AuditGuard;
import com.sandy.aster.aihub.service.audit.StorageService;
import com.sandy.aster.core.manifest.Manifest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** The whole hub over HTTP, with stand-ins for the models. */
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "aster.home=target/aster-home" )
class AiHubServerTest {

    private record Reply( int status, HttpResponse<String> raw, JsonNode body ) {
        JsonNode data() { return body.at( "/data" ) ; }
        String message() { return body.at( "/executionResult/message" ).asString() ; }
    }

    private static final Path HOME = Path.of( "target/aster-home" ) ;
    private static final Path TRAFFIC = HOME.resolve( "data/ai-hub/traffic" ) ;
    private static final String PIXEL = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==" ;

    private static TestDb db ;
    private static FakeModels fake ;
    private static int names ;

    @DynamicPropertySource
    static void surroundings( DynamicPropertyRegistry registry ) throws Exception {
        FileSystemUtils.deleteRecursively( HOME.resolve( "data" ) ) ;
        fake = new FakeModels() ;
        db = TestDb.fresh( "aster_ai_hub_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
    }

    @AfterAll
    static void clean() throws Exception {
        fake.stop() ;
        db.drop() ;
    }

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;
    @Autowired Environment env ;
    @Autowired AuditGuard guard ;
    @Autowired StorageService storage ;

    private final HttpClient client = HttpClient.newHttpClient() ;
    private long app ;
    private String key ;

    /** Each test has an application of its own, and gateways without holds. */
    @BeforeEach
    void setUp() throws Exception {
        fake.reset() ;
        JsonNode now = ok( "GET", "/Setup/Central", null ) ;
        Map<String, Object> price = Map.of( "input", 1, "output", 10 ) ;
        Map<String, Object> central = Map.of(
                "gateways", Map.of( "studio", gateway( "OLLAMA", false ), "router", gateway( "OPENROUTER", true ),
                                    "speech", gateway( "WHISPER", false ) ),
                "models", Map.of( "local", model( "studio", null, true ), "blind", model( "studio", null, false ),
                                  "free", model( "router", Map.of( "input", 0, "output", 0 ), true ), "paid", model( "router", price, true ), "whisper", model( "speech", null, false ) ),
                "aliases", Map.of( "best", "local" ) ) ;
        Map<String, Object> save = new HashMap<>( Map.of( "setup", central, "force", true ) ) ;
        save.put( "base", now.at( "/version" ).isNull() ? null : now.at( "/version" ).asLong() ) ;
        ok( "PUT", "/Setup/Central", save ) ;
        ok( "PUT", "/Setup/GatewayKey", Map.of( "gateway", "router", "key", "router-secret" ) ) ;
        for( String m : List.of( "local", "blind", "free", "paid", "whisper" ) ) {
            ok( "POST", "/Control/Release", Map.of( "model", m ) ) ;
            ok( "PUT", "/Control/PassThrough", Map.of( "model", m, "on", false ) ) ;
        }
        app = ok( "POST", "/Setup/App", Map.of( "name", "App " + ++names, "bounds", bounds( 10, List.of( "LOCAL", "FREE", "PAID" ) ) ) ).asLong() ;
        key = ok( "POST", "/Setup/App/" + app + "/Key", null ).asString() ;
        route( 0, Map.of( "local", List.of( "free", "paid" ), "free", List.of( "paid" ), "paid", List.of(), "blind", List.of() ) ) ;
    }

    // ---- The contract with Aster ----

    @Test
    void theManifestMatchesTheServer() throws Exception {
        Manifest manifest = Manifest.read( Path.of( "../app.json" ) ) ;
        assertThat( manifest.id() ).isEqualTo( env.getProperty( "aster.app-id" ) ) ;
        assertThat( Files.readString( Path.of( "src/main/resources/config/application.properties" ) ) ).contains( "server.port=" + manifest.server().port() + "\n" ) ;
    }

    // ---- Asking ----

    @Test
    void answersAndKeepsTheEvidence() throws Exception {
        Reply r = ask( Map.of( "root", "default", "prompt", "Hi", "purpose", "greet", "images", List.of( Map.of( "type", "image/png", "data", PIXEL ) ) ) ) ;
        assertThat( r.status() ).as( r.raw().body() ).isEqualTo( 200 ) ;
        assertThat( r.data().at( "/text" ).asString() ).isEqualTo( "Hello from local" ) ;
        assertThat( r.data().at( "/tier" ).asString() ).isEqualTo( "local" ) ;
        assertThat( r.data().at( "/tokens/in" ).asInt() ).isEqualTo( 100 ) ;
        assertThat( fake.bodies.getFirst().at( "/messages/0/images/0" ).asString() ).isEqualTo( PIXEL ) ;

        long id = r.data().at( "/id" ).asLong() ;
        JsonNode content = ok( "GET", "/Audit/Content/" + id, null ) ;
        assertThat( content.propertyNames() ).containsExactly( "request", "a1.sent", "a1.received", "result" ) ;
        assertThat( content.toString() ).contains( "sha256:" ).doesNotContain( PIXEL, key ) ;
        assertThat( mapper.readTree( content.at( "/a1.received" ).asString() ).at( "/body" ).asString() ).contains( "Hello from local" ) ;
        String hash = content.toString().replaceAll( "(?s).*?sha256:([0-9a-f]{64}).*", "$1" ) ;
        assertThat( call( "auditor", "GET", "/Audit/Content/" + id + "/Image/" + hash, null, null ).status() ).isEqualTo( 200 ) ;
        JsonNode job = ok( "GET", "/Audit/Job/" + id, null ) ;
        assertThat( job.at( "/job/purpose" ).asString() ).isEqualTo( "greet" ) ;
        assertThat( job.at( "/attempts/0/reason" ).asString() ).isEqualTo( "in its root" ) ;
    }

    @Test
    void onlyAKeyOpensTheDoor() throws Exception {
        Map<String, Object> ask = Map.of( "root", "default", "prompt", "Hi" ) ;
        assertThat( call( null, "POST", "/v1/Ask", ask, null ).status() ).isEqualTo( 401 ) ;
        assertThat( call( null, "POST", "/v1/Ask", ask, "aihub_wrong" ).status() ).isEqualTo( 401 ) ;
        long other = ok( "POST", "/Setup/App", Map.of( "name", "App " + ++names, "bounds", bounds( 0, List.of( "LOCAL" ) ) ) ).asLong() ;
        String otherKey = ok( "POST", "/Setup/App/" + other + "/Key", null ).asString() ;
        long id = ask( ask ).data().at( "/id" ).asLong() ;
        assertThat( call( null, "GET", "/v1/Job/" + id, null, otherKey ).status() ).isEqualTo( 404 ) ;
        long keyId = ok( "GET", "/Setup/App/" + other + "/Key", null ).at( "/0/id" ).asLong() ;
        ok( "DELETE", "/Setup/App/" + other + "/Key/" + keyId, null ) ;
        assertThat( call( null, "POST", "/v1/Ask", ask, otherKey ).status() ).isEqualTo( 401 ) ;
    }

    @Test
    void canInsistOnHttps() throws Exception {
        Map<String, Object> bounds = new HashMap<>( bounds( 0, List.of( "LOCAL" ) ) ) ;
        bounds.put( "httpsOnly", true ) ;
        ok( "PUT", "/Setup/App/" + app, Map.of( "enabled", true, "bounds", bounds ) ) ;
        assertThat( withProto( "http" ) ).isEqualTo( 403 ) ;
        assertThat( withProto( "https" ) ).isEqualTo( 200 ) ;
    }

    private int withProto( String proto ) throws Exception {
        return client.send( HttpRequest.newBuilder( URI.create( url( "/v1/Usage" ) ) ).header( "Authorization", "Bearer " + key )
                .header( "X-Forwarded-Proto", proto ).build(), HttpResponse.BodyHandlers.ofString() ).statusCode() ;
    }

    @Test
    void refusalsNameTheField() throws Exception {
        assertThat( ask( Map.of( "prompt", "Hi" ) ).message() ).isEqualTo( "'root' is missing" ) ;
        assertThat( ask( Map.of( "root", "default", "promt", "Hi" ) ).message() ).contains( "'promt'" ) ;
        assertThat( ask( Map.of( "root", "nowhere", "prompt", "Hi" ) ).status() ).isEqualTo( 404 ) ;
        assertThat( ask( Map.of( "root", "default", "prompt", "Hi", "model", "paid" ) ).status() ).isEqualTo( 403 ) ;
        assertThat( ask( Map.of( "root", "default", "prompt", "Hi", "schema", Map.of( "$ref", "http://x.example/s" ) ) ).status() ).isEqualTo( 400 ) ;
        assertThat( call( null, "POST", "/v1/Ask", "x".repeat( 20_000_001 ), key ).status() ).isEqualTo( 413 ) ;
        assertThat( fake.asked ).isEmpty() ;
    }

    @Test
    void holdsRepliesToTheSchema() throws Exception {
        Map<String, Object> schema = Map.of( "type", "object", "properties", Map.of( "n", Map.of( "type", "integer" ) ), "required", List.of( "n" ) ) ;
        fake.models.put( "local", Behaviour.says( "{\"n\":\"one\"}" ) ) ;
        fake.models.put( "free", Behaviour.says( "```json\n{\"n\":1}\n```" ) ) ;
        Reply r = ask( Map.of( "root", "default", "prompt", "Hi", "schema", schema ) ) ;
        assertThat( r.data().at( "/json/n" ).asInt() ).isEqualTo( 1 ) ;
        assertThat( r.data().at( "/attempts" ).asInt() ).isEqualTo( 3 ) ;
        assertThat( fake.asked ).containsExactly( "local", "local", "free" ) ;
        assertThat( fake.authorization ).isEqualTo( "Bearer router-secret" ) ;
    }

    @Test
    void aJobWithoutAnAnswerFails() throws Exception {
        for( String m : List.of( "local", "free", "paid" ) ) fake.models.put( m, Behaviour.fails( 500 ) ) ;
        Reply r = ask( Map.of( "root", "default", "prompt", "Hi" ) ) ;
        assertThat( r.status() ).isEqualTo( 502 ) ;
        assertThat( r.data().at( "/failure/kind" ).asString() ).isEqualTo( "serverError" ) ;
        assertThat( r.data().at( "/attempts" ).asInt() ).isEqualTo( 6 ) ;
    }

    @Test
    void inTheBackground() throws Exception {
        fake.models.put( "local", Behaviour.says( "Slow" ).after( 600 ) ) ;
        Map<String, Object> ask = Map.of( "root", "default", "prompt", "Hi", "id", "mine", "when", "today" ) ;
        Reply r = call( null, "POST", "/v1/Job", ask, key ) ;
        assertThat( r.status() ).isEqualTo( 202 ) ;
        long id = r.data().at( "/id" ).asLong() ;
        assertThat( call( null, "POST", "/v1/Job", ask, key ).data().at( "/id" ).asLong() ).isEqualTo( id ) ;
        assertThat( call( null, "GET", "/v1/Job/" + id + "?wait=10", null, key ).data().at( "/text" ).asString() ).isEqualTo( "Slow" ) ;
        assertThat( fake.asked ).hasSize( 1 ) ;
    }

    @Test
    void cancels() throws Exception {
        fake.models.put( "local", Behaviour.says( "Slow" ).after( 5000 ) ) ;
        long id = call( null, "POST", "/v1/Job", Map.of( "root", "default", "prompt", "Hi" ), key ).data().at( "/id" ).asLong() ;
        long second = call( null, "POST", "/v1/Job", Map.of( "root", "default", "prompt", "Hi" ), key ).data().at( "/id" ).asLong() ;
        long third = call( null, "POST", "/v1/Job", Map.of( "root", "default", "prompt", "Hi" ), key ).data().at( "/id" ).asLong() ;
        until( () -> fake.asked.size() == 2 ) ;
        assertThat( call( null, "DELETE", "/v1/Job/" + third, null, key ).data().at( "/state" ).asString() ).isEqualTo( "CANCELLED" ) ;
        assertThat( call( null, "DELETE", "/v1/Job/" + id, null, key ).data().at( "/state" ).asString() ).isEqualTo( "CANCELLED" ) ;
        call( null, "DELETE", "/v1/Job/" + second, null, key ) ;
        assertThat( fake.asked ).hasSize( 2 ) ;
    }

    @Test
    void inOpenAisFormat() throws Exception {
        Map<String, Object> body = Map.of( "model", "default", "temperature", 0.3, "messages", List.of( Map.of( "role", "user", "content",
                List.of( Map.of( "type", "text", "text", "Hi" ), Map.of( "type", "image_url", "image_url", Map.of( "url", "data:image/png;base64," + PIXEL ) ) ) ) ) ) ;
        Reply r = call( null, "POST", "/v1/chat/completions", body, key ) ;
        assertThat( r.body().at( "/choices/0/message/content" ).asString() ).isEqualTo( "Hello from local" ) ;
        assertThat( r.raw().headers().firstValue( "X-AI-Hub-Job" ) ).isPresent() ;
        assertThat( call( null, "POST", "/v1/chat/completions", Map.of( "model", "default", "stream", true ), key ).body().at( "/error/message" ).asString() ).contains( "stream" ) ;
        assertThat( call( null, "POST", "/v1/chat/completions", body, "wrong" ).body().at( "/error/code" ).asInt() ).isEqualTo( 401 ) ;
    }

    // ---- Speech ----

    /** A new application gets a root for speech, if there is a model for it. */
    private void speechApp() throws Exception {
        app = ok( "POST", "/Setup/App", Map.of( "name", "App " + ++names, "bounds", bounds( 10, List.of( "LOCAL", "FREE", "PAID" ) ) ) ).asLong() ;
        key = ok( "POST", "/Setup/App/" + app + "/Key", null ).asString() ;
    }

    /** A tone that stops for a moment each second, as speech does. */
    static byte[] speech( int seconds ) {
        ByteBuffer b = ByteBuffer.allocate( seconds * 32000 ).order( ByteOrder.LITTLE_ENDIAN ) ;
        for( int i = 0 ; i < seconds * 16000 ; i++ ) b.putShort( (short)( i % 16000 < 12000 ? 8000 * Math.sin( i * 0.1 ) : i % 3 ) ) ;
        return b.array() ;
    }

    private static byte[] wav( byte[] samples ) {
        return ByteBuffer.allocate( 44 + samples.length ).put( "RIFF0000WAVE".getBytes( StandardCharsets.US_ASCII ) ).position( 44 ).put( samples ).array() ;
    }

    private Reply upload( String path, String bearer, String file, byte[] content, String... fields ) throws Exception {
        ByteArrayOutputStream body = new ByteArrayOutputStream() ;
        for( int i = 0 ; i < fields.length ; i += 2 ) {
            body.writeBytes( ( "--XX\r\nContent-Disposition: form-data; name=\"" + fields[ i ] + "\"\r\n\r\n" + fields[ i + 1 ] + "\r\n" ).getBytes( StandardCharsets.UTF_8 ) ) ;
        }
        if( content != null ) {
            body.writeBytes( ( "--XX\r\nContent-Disposition: form-data; name=\"" + file + "\"; filename=\"a\"\r\n\r\n" ).getBytes( StandardCharsets.UTF_8 ) ) ;
            body.writeBytes( content ) ;
            body.writeBytes( "\r\n".getBytes( StandardCharsets.UTF_8 ) ) ;
        }
        body.writeBytes( "--XX--\r\n".getBytes( StandardCharsets.UTF_8 ) ) ;
        HttpResponse<String> r = client.send( HttpRequest.newBuilder( URI.create( url( path ) ) ).header( "Authorization", "Bearer " + bearer )
                .header( "Content-Type", "multipart/form-data; boundary=XX" ).POST( HttpRequest.BodyPublishers.ofByteArray( body.toByteArray() ) ).build(),
                HttpResponse.BodyHandlers.ofString() ) ;
        JsonNode json = mapper.createObjectNode() ;
        try { json = mapper.readTree( r.body() ) ; } catch( RuntimeException e ) { /* Only text */ }
        return new Reply( r.statusCode(), r, json ) ;
    }

    @Test
    void writesDownARecording() throws Exception {
        speechApp() ;
        byte[] sound = wav( speech( 3 ) ) ;
        Reply r = upload( "/v1/Transcribe", key, "audio", sound, "root", "dictation", "hint", "moles, naïve", "language", "en", "purpose", "question" ) ;
        assertThat( r.status() ).as( r.raw().body() ).isEqualTo( 200 ) ;
        assertThat( r.data().at( "/text" ).asString() ).isEqualTo( "word1 word2 word3" ) ;
        assertThat( r.data().at( "/model" ).asString() ).isEqualTo( "whisper" ) ;
        assertThat( fake.forms.getFirst() ).contains( "name=\"prompt\"", "moles, na", "name=\"language\"\r\n\r\nen\r\n" ) ;

        long id = r.data().at( "/id" ).asLong() ;
        assertThat( ok( "GET", "/Audit/Job/" + id, null ).at( "/attempts/0/audioMs" ).asLong() ).isBetween( 3000L, 3010L ) ;
        JsonNode request = mapper.readTree( ok( "GET", "/Audit/Content/" + id, null ).at( "/request" ).asString() ) ;
        assertThat( request.at( "/audio/type" ).asString() ).isEqualTo( "audio/wav" ) ;
        String hash = request.at( "/audio/data" ).asString().substring( "sha256:".length() ) ;
        HttpResponse<byte[]> kept = client.send( HttpRequest.newBuilder( URI.create( url( "/Audit/Content/" + id + "/Image/" + hash ) ) )
                .header( "X-Aster-User-Id", "1" ).header( "X-Aster-User", "tester" ).header( "X-Aster-Roles", "auditor" ).build(), HttpResponse.BodyHandlers.ofByteArray() ) ;
        assertThat( kept.body() ).isEqualTo( sound ) ;
        String today = LocalDate.now().toString() ;
        assertThat( ok( "GET", "/Usage/Report?from=" + today + "&to=" + today, null ).at( "/lines" ).valueStream()
                .filter( l -> l.at( "/model" ).asString().equals( "whisper" ) ).mapToLong( l -> l.at( "/audioMs" ).asLong() ).sum() ).isGreaterThanOrEqualTo( 3000 ) ;
    }

    @Test
    void writesDownInOpenAisFormat() throws Exception {
        speechApp() ;
        Reply r = upload( "/v1/audio/transcriptions", key, "file", wav( speech( 2 ) ), "model", "dictation", "temperature", "0" ) ;
        assertThat( r.body().at( "/text" ).asString() ).isEqualTo( "word1 word2" ) ;
        assertThat( upload( "/v1/audio/transcriptions", "wrong", "file", wav( speech( 2 ) ), "model", "dictation" ).body().at( "/error/code" ).asInt() ).isEqualTo( 401 ) ;
    }

    @Test
    void refusesWhatIsNoSpeech() throws Exception {
        speechApp() ;
        assertThat( upload( "/v1/Transcribe", key, "audio", "Hello, I am only text".getBytes(), "root", "dictation" ).message() ).contains( "'audio' must be a WAV" ) ;
        assertThat( upload( "/v1/Transcribe", key, "audio", null, "root", "dictation" ).message() ).contains( "'audio' is missing" ) ;
        assertThat( upload( "/v1/Transcribe", key, "audio", wav( speech( 1 ) ), "root", "dictation", "hnt", "x" ).message() ).contains( "'hnt'" ) ;
        assertThat( upload( "/v1/Transcribe", key, "audio", new byte[ 20_500_000 ], "root", "dictation" ).status() ).isEqualTo( 413 ) ;
        assertThat( upload( "/v1/Transcribe", key, "audio", wav( speech( 1 ) ), "root", "default" ).message() ).contains( "can be used for speech" ) ;
        assertThat( ask( Map.of( "root", "dictation", "prompt", "Hi" ) ).message() ).contains( "can be used for text" ) ;
        assertThat( fake.asked ).isEmpty() ;
    }

    /** A browser of another site, which has only the ticket. */
    private static class Speaker implements WebSocket.Listener {
        final BlockingQueue<JsonNode> heard = new LinkedBlockingQueue<>() ;
        final CompletableFuture<Integer> closed = new CompletableFuture<>() ;
        private final StringBuilder text = new StringBuilder() ;
        private final ObjectMapper mapper ;
        Speaker( ObjectMapper mapper ) { this.mapper = mapper ; }
        @Override public CompletionStage<?> onText( WebSocket ws, CharSequence data, boolean last ) {
            text.append( data ) ;
            if( last ) {
                heard.add( mapper.readTree( text.toString() ) ) ;
                text.setLength( 0 ) ;
            }
            ws.request( 1 ) ;
            return null ;
        }
        @Override public CompletionStage<?> onClose( WebSocket ws, int code, String reason ) { closed.complete( code ) ; return null ; }
        JsonNode next() throws Exception {
            JsonNode n = heard.poll( 10, TimeUnit.SECONDS ) ;
            assertThat( n ).isNotNull() ;
            return n ;
        }
    }

    private WebSocket connect( Speaker speaker ) throws Exception {
        return client.newWebSocketBuilder().header( "Origin", "https://elsewhere.example.com" )
                     .buildAsync( URI.create( "ws://127.0.0.1:" + port + "/v1/Dictation/Live" ), speaker ).get( 5, TimeUnit.SECONDS ) ;
    }

    private static void speak( WebSocket ws, byte[] samples ) throws Exception {
        for( int i = 0 ; i < samples.length ; i += 3200 ) ws.sendBinary( ByteBuffer.wrap( samples, i, 3200 ), true ).get( 5, TimeUnit.SECONDS ) ;
    }

    @Test
    void writesWhileSomebodySpeaks() throws Exception {
        speechApp() ;
        String ticket = call( null, "POST", "/v1/Dictation", Map.of( "root", "dictation", "hint", "aniline", "ref", "q7" ), key ).data().at( "/ticket" ).asString() ;
        Speaker s = new Speaker( mapper ) ;
        WebSocket ws = connect( s ) ;
        ws.sendText( "{\"ticket\":\"" + ticket + "\"}", true ).get( 5, TimeUnit.SECONDS ) ;
        assertThat( s.next().at( "/state" ).asString() ).isEqualTo( "ready" ) ;
        speak( ws, speech( 2 ) ) ;
        JsonNode first = s.next() ;
        while( !first.at( "/newest" ).asString().contains( "word2" ) ) first = s.next() ;
        speak( ws, speech( 2 ) ) ;
        JsonNode second = s.next() ;
        while( !second.toString().contains( "word4" ) ) second = s.next() ;
        assertThat( second.at( "/settled" ).asString() ).startsWith( "word1 word2" ) ;
        ws.sendText( "{\"end\":true}", true ).get( 5, TimeUnit.SECONDS ) ;
        JsonNode last = s.next() ;
        while( last.at( "/state" ).asString().equals( "hears" ) ) last = s.next() ;
        assertThat( last.at( "/state" ).asString() ).as( last.toString() ).isEqualTo( "done" ) ;
        assertThat( last.at( "/text" ).asString() ).isEqualTo( "word1 word2 word3 word4" ) ;
        assertThat( s.closed.get( 5, TimeUnit.SECONDS ) ).isEqualTo( 1000 ) ;
        assertThat( fake.forms ).allMatch( f -> f.contains( "aniline" ) ) ;

        // One job, however often it was written down
        assertThat( ok( "GET", "/Audit/Job?app=" + app, null ).at( "/total" ).asInt() ).isEqualTo( 1 ) ;
        assertThat( ok( "GET", "/Audit/Job/" + last.at( "/job" ).asLong(), null ).at( "/job/ref" ).asString() ).isEqualTo( "q7" ) ;

        Speaker again = new Speaker( mapper ) ;
        connect( again ).sendText( "{\"ticket\":\"" + ticket + "\"}", true ) ;
        assertThat( again.next().at( "/reason" ).asString() ).contains( "ticket" ) ;
    }

    @Test
    void keepsWhatWasSaidAlthoughTheBrowserIsGone() throws Exception {
        speechApp() ;
        for( String end : List.of( "gone", "cancel", "silence" ) ) {
            String ticket = ok( "POST", "/Control/Dictation/" + app, null ).at( "/ticket" ).asString() ;
            Speaker s = new Speaker( mapper ) ;
            WebSocket ws = connect( s ) ;
            ws.sendText( "{\"ticket\":\"" + ticket + "\"}", true ).get( 5, TimeUnit.SECONDS ) ;
            s.next() ;
            speak( ws, end.equals( "silence" ) ? new byte[ 64000 ] : speech( 2 ) ) ;
            switch( end ) {
                case "gone" -> ws.sendClose( 1000, "" ) ;
                case "cancel" -> ws.sendText( "{\"cancel\":true}", true ) ;
                default -> {
                    ws.sendText( "{\"end\":true}", true ) ;
                    JsonNode done = s.next() ;
                    assertThat( done.at( "/state" ).asString() + done.at( "/text" ).asString() ).isEqualTo( "done" ) ;
                }
            }
            until( () -> ok( "GET", "/Audit/Job?app=" + app + "&state=DONE", null ).at( "/total" ).asInt() == 1 ) ;
        }
        Thread.sleep( 300 ) ;
        assertThat( ok( "GET", "/Audit/Job?app=" + app, null ).at( "/total" ).asInt() ).isEqualTo( 1 ) ;
    }

    @Test
    void tellsIfSpeechCantBeWrittenDown() throws Exception {
        assertThat( call( "operator", "POST", "/Control/Dictation/" + app, null, null ).message() ).contains( "no root for speech" ) ;
        assertThat( call( null, "POST", "/v1/Dictation", Map.of( "root", "default" ), key ).message() ).contains( "can be used for speech" ) ;
        assertThat( call( null, "POST", "/v1/Dictation", Map.of( "root", "default" ), "wrong" ).status() ).isEqualTo( 401 ) ;
        speechApp() ;
        fake.models.put( "whisper", Behaviour.fails( 400 ) ) ;
        String ticket = ok( "POST", "/Control/Dictation/" + app, null ).at( "/ticket" ).asString() ;
        Speaker s = new Speaker( mapper ) ;
        WebSocket ws = connect( s ) ;
        ws.sendText( "{\"ticket\":\"" + ticket + "\"}", true ).get( 5, TimeUnit.SECONDS ) ;
        s.next() ;
        speak( ws, speech( 1 ) ) ;
        ws.sendText( "{\"end\":true}", true ).get( 5, TimeUnit.SECONDS ) ;
        assertThat( s.next().toString() ).contains( "failed", "broken" ) ;
        assertThat( ok( "POST", "/Setup/GatewayTest?gateway=speech", null ).at( "/problem" ).isNull() ).isTrue() ;
    }

    // ---- Money ----

    @Test
    void aSpentBudgetStopsOnlyPaidModels() throws Exception {
        ok( "PUT", "/Setup/App/" + app, Map.of( "enabled", true, "bounds", bounds( 1, List.of( "LOCAL", "FREE", "PAID" ) ) ) ) ;
        fake.models.put( "local", Behaviour.fails( 400 ) ) ;
        fake.models.put( "free", Behaviour.fails( 500 ) ) ;
        fake.models.put( "paid", Behaviour.says( "Dear" ).costing( 1.5 ) ) ;
        Reply r = ask( Map.of( "root", "default", "prompt", "Hi" ) ) ;
        assertThat( r.data().at( "/cost" ).decimalValue() ).isEqualByComparingTo( "1.5" ) ;
        assertThat( call( null, "GET", "/v1/Usage", null, key ).data().at( "/budget/spentToday" ).decimalValue() ).isEqualByComparingTo( "1.5" ) ;

        long id = call( null, "POST", "/v1/Job", Map.of( "root", "default", "prompt", "Hi" ), key ).data().at( "/id" ).asLong() ;
        assertThat( call( null, "GET", "/v1/Job/" + id + "?wait=2", null, key ).data().at( "/state" ).asString() ).isEqualTo( "WAITING" ) ;
        assertThat( fake.asked.stream().filter( "paid"::equals ) ).hasSize( 1 ) ;
        ok( "PUT", "/Setup/App/" + app, Map.of( "enabled", true, "bounds", bounds( 10, List.of( "LOCAL", "FREE", "PAID" ) ) ) ) ;
        assertThat( call( null, "GET", "/v1/Job/" + id + "?wait=10", null, key ).data().at( "/text" ).asString() ).isEqualTo( "Dear" ) ;

        String today = LocalDate.now().toString() ;
        JsonNode report = ok( "GET", "/Usage/Report?from=" + today + "&to=" + today, null ) ;
        assertThat( report.at( "/whyPaid" ).toString() ).contains( "after free failed: server error" ) ;
    }

    @Test
    void theCacheAnswersTheSameQuestion() throws Exception {
        route( 1, Map.of( "local", List.of() ) ) ;
        Map<String, Object> ask = Map.of( "root", "default", "prompt", "Same" ) ;
        ask( ask ) ;
        Reply r = ask( ask ) ;
        assertThat( r.data().at( "/fromCache" ).asBoolean() ).isTrue() ;
        assertThat( r.data().at( "/text" ).asString() ).isEqualTo( "Hello from local" ) ;
        ask( Map.of( "root", "default", "prompt", "Same", "fresh", true ) ) ;
        ask( Map.of( "root", "default", "prompt", "Other" ) ) ;
        assertThat( fake.asked ).hasSize( 3 ) ;
    }

    @Test
    void whatCanWaitNeverPays() throws Exception {
        fake.models.put( "local", Behaviour.fails( 400 ) ) ;
        fake.models.put( "free", Behaviour.fails( 500 ) ) ;
        long id = call( null, "POST", "/v1/Job", Map.of( "root", "default", "prompt", "Hi", "when", "whenever" ), key ).data().at( "/id" ).asLong() ;
        assertThat( call( null, "GET", "/v1/Job/" + id + "?wait=10", null, key ).data().at( "/state" ).asString() ).isEqualTo( "FAILED" ) ;
        assertThat( fake.asked ).doesNotContain( "paid" ) ;
    }

    // ---- Running it ----

    @Test
    void aDailyLimitHoldsBackOnlyItsTier() throws Exception {
        fake.models.put( "local", Behaviour.fails( 400 ) ) ;
        fake.models.put( "free", Behaviour.fails( 429 ) ) ;
        assertThat( ask( Map.of( "root", "default", "prompt", "Hi" ) ).data().at( "/model" ).asString() ).isEqualTo( "paid" ) ;
        assertThat( ask( Map.of( "root", "default", "prompt", "Hi" ) ).data().at( "/model" ).asString() ).isEqualTo( "paid" ) ;
        assertThat( fake.asked ).containsExactly( "local", "free", "paid", "local", "paid" ) ;
    }

    @Test
    void passesThroughToTheFallback() throws Exception {
        ok( "PUT", "/Control/PassThrough", Map.of( "model", "local", "on", true ) ) ;
        assertThat( ask( Map.of( "root", "default", "prompt", "Hi" ) ).data().at( "/model" ).asString() ).isEqualTo( "free" ) ;
    }

    @Test
    void nothingIsSentIfItCantBeStored() throws Exception {
        Files.move( TRAFFIC, HOME.resolve( "moved" ) ) ;
        Files.writeString( TRAFFIC, "in the way" ) ;
        try {
            assertThat( ask( Map.of( "root", "default", "prompt", "Hi" ) ).status() ).isEqualTo( 503 ) ;
            assertThat( guard.problem() ).isNotNull() ;
            assertThat( fake.asked ).isEmpty() ;
        }
        finally {
            Files.delete( TRAFFIC ) ;
            Files.move( HOME.resolve( "moved" ), TRAFFIC ) ;
        }
        guard.check() ;
        assertThat( ask( Map.of( "root", "default", "prompt", "Hi" ) ).status() ).isEqualTo( 200 ) ;
    }

    @Test
    void showsWhatGoesOn() throws Exception {
        BlockingQueue<String> messages = new LinkedBlockingQueue<>() ;
        WebSocket.Listener listener = new WebSocket.Listener() {
            private final StringBuilder text = new StringBuilder() ;
            @Override public CompletionStage<?> onText( WebSocket ws, CharSequence data, boolean last ) {
                text.append( data ) ;
                if( last ) {
                    messages.add( text.toString() ) ;
                    text.setLength( 0 ) ;
                }
                ws.request( 1 ) ;
                return null ;
            }
        } ;
        WebSocket ws = client.newWebSocketBuilder().header( "X-Aster-User-Id", "1" ).header( "X-Aster-User", "tester" ).header( "X-Aster-Roles", "viewer" )
                             .buildAsync( URI.create( "ws://127.0.0.1:" + port + "/Live" ), listener ).get( 5, TimeUnit.SECONDS ) ;
        assertThat( messages.poll( 5, TimeUnit.SECONDS ) ).contains( "\"gateways\"" ) ;
        ask( Map.of( "root", "default", "prompt", "Top secret", "purpose", "watched" ) ) ;
        String seen = "" ;
        while( !seen.contains( "watched" ) ) {
            seen = messages.poll( 5, TimeUnit.SECONDS ) ;
            assertThat( seen ).isNotNull().doesNotContain( "Top secret", "Hello from" ) ;
        }
        ws.abort() ;
        assertThat( client.newWebSocketBuilder().buildAsync( URI.create( "ws://127.0.0.1:" + port + "/Live" ), listener )
                          .handle( ( w, e ) -> e != null ).get( 5, TimeUnit.SECONDS ) ).isTrue() ;
    }

    @Test
    void sortsAndFiltersTheListOfJobs() throws Exception {
        for( String purpose : List.of( "b_100%", "a", "c" ) ) {
            ask( Map.of( "root", "default", "prompt", "Hi " + purpose, "purpose", purpose, "ref", "Page " + purpose ) ) ;
        }
        assertThat( purposes( "" ) ).containsExactly( "c", "a", "b_100%" ) ;
        assertThat( purposes( "&sort=PURPOSE" ) ).containsExactly( "a", "b_100%", "c" ) ;
        assertThat( purposes( "&sort=PURPOSE&descending=true&offset=1&count=1" ) ).containsExactly( "b_100%" ) ;
        for( String sort : List.of( "ID", "ASKED", "APP", "ROOT", "REF", "MODEL", "TIER", "STATE", "ATTEMPTS", "TOOK" ) ) {
            assertThat( purposes( "&sort=" + sort ) ).as( sort ).hasSize( 3 ) ;
        }
        // Part of a text, in which these characters mean nothing special
        assertThat( purposes( "&purpose=_100%25" ) ).containsExactly( "b_100%" ) ;
        assertThat( purposes( "&ref=page" ) ).hasSize( 3 ) ;
        assertThat( purposes( "&ref=%25" ) ).containsExactly( "b_100%" ) ;
        assertThat( purposes( "&state=DONE,FAILED&minAttempts=1&maxAttempts=1&minTook=0&maxTook=600000" ) ).hasSize( 3 ) ;
        assertThat( purposes( "&state=CACHED" ) ).isEmpty() ;
        assertThat( purposes( "&minTook=600000" ) ).isEmpty() ;
        assertThat( call( "auditor", "GET", "/Audit/Job?sort=password", null, null ).status() ).isEqualTo( 400 ) ;
        // Each word in any column
        assertThat( purposes( "&search=page%20_100%25" ) ).containsExactly( "b_100%" ) ;
        assertThat( purposes( "&search=done" ) ).hasSize( 3 ) ;
        assertThat( purposes( "&search=done%20nowhere" ) ).isEmpty() ;
        JsonNode second = ok( "GET", "/Audit/Job?app=" + app + "&offset=1&count=1", null ) ;
        assertThat( second.at( "/total" ).asInt() ).isEqualTo( 3 ) ;
        long last = second.at( "/lastId" ).asLong() ;
        assertThat( last ).isGreaterThan( second.at( "/rows/0/id" ).asLong() ) ;
        assertThat( purposes( "&search=" + last ) ).containsExactly( "c" ) ;
        assertThat( ok( "GET", "/Audit/App", null ).findValuesAsString( "id" ) ).contains( String.valueOf( app ) ) ;
    }

    @Test
    void deletesSelectedJobsAndThoseThatWereFound() throws Exception {
        for( String purpose : List.of( "a", "b", "c", "d" ) ) ask( Map.of( "root", "default", "prompt", "Hi " + purpose, "purpose", purpose ) ) ;
        String name = ok( "GET", "/Setup/App/" + app, null ).at( "/name" ).asString() ;
        JsonNode found = ok( "GET", "/Audit/Job?app=" + app, null ) ;
        long d = found.at( "/rows/0/id" ).asLong() ;
        long c = found.at( "/rows/1/id" ).asLong() ;
        // Nothing without a choice, whatever is misspelt
        assertThat( call( "operator", "DELETE", "/Audit/Job", null, null ).status() ).isEqualTo( 400 ) ;
        assertThat( call( "operator", "DELETE", "/Audit/Job?id=" + d, null, null ).status() ).isEqualTo( 400 ) ;
        JsonNode done = ok( "DELETE", "/Audit/Job?ids=" + c, null ) ;
        assertThat( done.at( "/active" ).asBoolean() ).isFalse() ;
        assertThat( done.at( "/done" ).asInt() ).isEqualTo( 1 ) ;
        assertThat( purposes( "" ) ).containsExactly( "d", "b", "a" ) ;
        // The newest came after the list was shown
        assertThat( ok( "DELETE", "/Audit/Job?app=" + app + "&maxId=" + c, null ).at( "/done" ).asInt() ).isEqualTo( 2 ) ;
        assertThat( purposes( "" ) ).containsExactly( "d" ) ;
        assertThat( requestsOf( name ) ).isEqualTo( 4 ) ;
        assertThat( ok( "GET", "/Setup/Event?action=JOBS_DELETED&detail=" + c, null ).at( "/total" ).asInt() ).isEqualTo( 1 ) ;
        assertThat( storage.difference() ).isZero() ;
    }

    @Test
    void searchesAndDeletesWhatPeopleDid() throws Exception {
        String name = ok( "GET", "/Setup/App/" + app, null ).at( "/name" ).asString() ;
        ok( "POST", "/Setup/App/" + app + "/Key", null ) ;
        String mine = "/Setup/Event?search=" + name.replace( " ", "%20" ) ;
        JsonNode found = ok( "GET", mine + "%20KEY%20created&by=tester", null ) ;
        assertThat( found.at( "/total" ).asInt() ).isPositive() ;
        assertThat( found.at( "/rows/0/action" ).asString() ).isEqualTo( "KEY_CREATED" ) ;
        for( String sort : List.of( "AT", "BY", "ACTION", "TARGET", "DETAIL" ) ) {
            assertThat( ok( "GET", "/Setup/Event?count=1&sort=" + sort, null ).at( "/rows" ).size() ).as( sort ).isEqualTo( 1 ) ;
        }
        assertThat( ok( "GET", "/Setup/Event/Choices", null ).at( "/actions" ).toString() ).contains( "KEY_CREATED" ) ;
        assertThat( call( "operator", "DELETE", "/Setup/Event", null, null ).status() ).isEqualTo( 400 ) ;
        long id = found.at( "/rows/0/id" ).asLong() ;
        assertThat( ok( "DELETE", "/Setup/Event?ids=" + id, null ).asInt() ).isEqualTo( 1 ) ;
        assertThat( ok( "GET", "/Setup/Event?ids=" + id, null ).at( "/total" ).asInt() ).isZero() ;
        assertThat( ok( "GET", "/Setup/Event", null ).at( "/rows/0/action" ).asString() ).isEqualTo( "USER_ACTIONS_DELETED" ) ;
    }

    private List<String> purposes( String query ) throws Exception {
        List<String> found = new ArrayList<>() ;
        ok( "GET", "/Audit/Job?app=" + app + query, null ).at( "/rows" ).forEach( j -> found.add( j.at( "/purpose" ).asString() ) ) ;
        return found ;
    }

    @Test
    void prunesFilesAndKeepsTheCosts() throws Exception {
        ask( Map.of( "root", "default", "prompt", "Hi", "images", List.of( Map.of( "type", "image/png", "data", PIXEL ) ) ) ) ;
        String name = ok( "GET", "/Setup/App/" + app, null ).at( "/name" ).asString() ;
        String today = LocalDate.now().toString() ;
        Map<String, Object> files = Map.of( "from", today, "to", today, "app", name, "rows", false ) ;
        assertThat( ok( "POST", "/Prune/Preview", files ).at( "/count" ).asInt() ).isEqualTo( 1 ) ;
        prune( files ) ;
        JsonNode job = ok( "GET", "/Audit/Job?app=" + app, null ).at( "/rows/0" ) ;
        assertThat( job.at( "/prunedAt" ).isNull() ).isFalse() ;
        assertThat( call( "auditor", "GET", "/Audit/Content/" + job.at( "/id" ).asLong(), null, null ).status() ).isEqualTo( 404 ) ;
        assertThat( call( null, "GET", "/v1/Job/" + job.at( "/id" ).asLong(), null, key ).data().at( "/note" ).asString() ).contains( "pruned" ) ;

        long before = requestsOf( name ) ;
        prune( Map.of( "from", today, "to", today, "app", name, "rows", true ) ) ;
        assertThat( ok( "GET", "/Audit/Job?app=" + app, null ).at( "/total" ).asInt() ).isZero() ;
        assertThat( requestsOf( name ) ).isEqualTo( before ).isEqualTo( 1 ) ;

        // All of it, and then nothing is left on the disk
        prune( Map.of( "from", today, "to", today, "rows", true ) ) ;
        try( Stream<Path> left = Files.walk( TRAFFIC ) ) {
            assertThat( left.filter( Files::isRegularFile ) ).isEmpty() ;
        }
        assertThat( storage.difference() ).isZero() ;
    }

    private void prune( Map<String, Object> request ) throws Exception {
        ok( "POST", "/Prune", request ) ;
        until( () -> !ok( "GET", "/Audit/Storage", null ).at( "/pruning/active" ).asBoolean() ) ;
        assertThat( ok( "GET", "/Audit/Storage", null ).at( "/pruning/problem" ).isNull() ).isTrue() ;
    }

    private long requestsOf( String app ) throws Exception {
        String today = LocalDate.now().toString() ;
        long sum = 0 ;
        for( JsonNode l : ok( "GET", "/Usage/Report?from=" + today + "&to=" + today, null ).at( "/lines" ) ) {
            if( l.at( "/app" ).asString().equals( app ) ) sum += l.at( "/requests" ).asLong() ;
        }
        return sum ;
    }

    // ---- Configuration ----

    @Test
    void warnsBeforeACentralChangeBreaksAnApplication() throws Exception {
        JsonNode now = ok( "GET", "/Setup/Central", null ) ;
        Map<String, Object> save = Map.of( "base", now.at( "/version" ).asLong(), "force", false, "setup",
                                           Map.of( "gateways", Map.of( "studio", gateway( "OLLAMA", false ) ), "models", Map.of(), "aliases", Map.of() ) ) ;
        Reply r = call( "operator", "PUT", "/Setup/Central", save, null ) ;
        assertThat( r.status() ).isEqualTo( 409 ) ;
        assertThat( r.data().toString() ).contains( "App " + names ) ;
        assertThat( call( "operator", "PUT", "/Setup/Central", Map.of( "base", 0, "force", true, "setup", Map.of() ), null ).status() ).isEqualTo( 409 ) ;
    }

    @Test
    void aMisspeltSettingIsRefused() throws Exception {
        long version = ok( "GET", "/Setup/App/" + app, null ).at( "/version" ).asLong() ;
        Reply r = call( "operator", "PUT", "/Setup/App/" + app + "/Routing", Map.of( "base", version, "setup", Map.of( "rots", Map.of() ) ), null ) ;
        assertThat( r.status() ).isEqualTo( 400 ) ;
        assertThat( r.message() ).startsWith( "Not saved: " ) ;
        assertThat( r.data().at( "/0" ).asString() ).isEqualTo( "The configuration has an unknown setting \"rots\". Did you mean \"roots\"?" ) ;
    }

    @Test
    void neverShowsAGatewaysKey() throws Exception {
        assertThat( ok( "GET", "/Setup/Central", null ).toString() ).contains( "router" ).doesNotContain( "router-secret" ) ;
    }

    // ---- Helpers ----

    private static Map<String, Object> gateway( String type, boolean cloud ) {
        return Map.of( "type", type, "url", fake.url(), "enabled", true, "cloud", cloud, "connectTimeoutSeconds", 2, "cooldownSeconds", 5,
                       "maxParallel", 0, "rpm", 0, "rpd", 0 ) ;
    }

    private static Map<String, Object> model( String gateway, Object price, boolean images ) {
        Map<String, Object> m = new HashMap<>( Map.of( "gateway", gateway, "enabled", true, "cloud", false, "maxParallel", 0, "rpm", 0, "rpd", 0,
                                                       "images", images, "schema", true ) ) ;
        m.put( "price", price ) ;
        return m ;
    }

    private static Map<String, Object> bounds( int budget, List<String> tiers ) {
        return Map.of( "tiers", tiers, "dailyBudget", budget, "monthlyBudget", budget * 10, "mayPin", false, "httpsOnly", false, "maxWaiting", 50 ) ;
    }

    /** One root with the local model, one retry, and the given fallbacks. */
    private void route( int cacheHours, Map<String, List<String>> fallbacks ) throws Exception {
        Map<String, Object> models = new HashMap<>() ;
        fallbacks.forEach( ( m, list ) -> models.put( m, Map.of( "enabled", true, "maxParallel", 2, "timeoutSeconds", 20, "retries", 1, "reasoning", false,
                "schema", true, "promptCaching", false, "rpm", 0, "rpd", 0, "fallback", list.isEmpty() ? Map.of() : Map.of( "default", list ) ) ) ) ;
        Map<String, Object> setup = Map.of( "roots", Map.of( "default", Map.of( "models", List.of( "best" ), "localOnly", false, "cacheHours", cacheHours ) ),
                                            "models", models ) ;
        ok( "PUT", "/Setup/App/" + app + "/Routing", Map.of( "base", ok( "GET", "/Setup/App/" + app, null ).at( "/version" ).asLong(), "setup", setup ) ) ;
    }

    private interface Check { boolean isTrue() throws Exception ; }

    private static void until( Check check ) throws Exception {
        for( int i = 0 ; i < 100 ; i++ ) {
            if( check.isTrue() ) return ;
            Thread.sleep( 50 ) ;
        }
        throw new AssertionError( "It didn't happen" ) ;
    }

    private String url( String path ) { return "http://127.0.0.1:" + port + path ; }

    private Reply ask( Map<String, Object> body ) throws Exception { return call( null, "POST", "/v1/Ask", body, key ) ; }

    private JsonNode ok( String method, String path, Object body ) throws Exception {
        Reply r = call( "viewer,auditor,operator", method, path, body, null ) ;
        assertThat( r.status() ).as( method + " " + path + ": " + r.raw().body() ).isEqualTo( 200 ) ;
        return r.data() ;
    }

    private Reply call( String roles, String method, String path, Object body, String bearer ) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder( URI.create( url( path ) ) ).timeout( Duration.ofSeconds( 60 ) ).header( "Content-Type", "application/json" )
                .method( method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString( mapper.writeValueAsString( body ) ) ) ;
        if( roles != null ) b.header( "X-Aster-User-Id", "1" ).header( "X-Aster-User", "tester" ).header( "X-Aster-Roles", roles ) ;
        if( bearer != null ) b.header( "Authorization", "Bearer " + bearer ) ;
        HttpResponse<String> r = client.send( b.build(), HttpResponse.BodyHandlers.ofString() ) ;
        JsonNode json = mapper.createObjectNode() ;
        try { json = mapper.readTree( r.body() ) ; } catch( RuntimeException e ) { /* An image */ }
        return new Reply( r.statusCode(), r, json ) ;
    }
}
