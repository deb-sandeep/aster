package com.sandy.aster.aihub.service.provider;

import com.sandy.aster.aihub.service.provider.Message.Image;
import com.sandy.aster.aihub.service.routing.FailureKind;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** The server of whisper.cpp, which writes speech down. It has one model, loaded at its start. */
@RequiredArgsConstructor
class WhisperProvider implements Provider {

    private static final String FILE = "file" ;

    private final ObjectMapper mapper ;

    @Override public String path() { return "/inference" ; }

    /** The fields of the form, with the hash in place of the sound. */
    @Override
    public ObjectNode body( ModelCall call, Function<Image, String> images ) {
        Recording r = call.recording() ;
        ObjectNode fields = mapper.createObjectNode() ;
        // Also tells how long the recording is
        fields.put( "response_format", "verbose_json" ) ;
        if( r.language() != null ) fields.put( "language", r.language() ) ;
        if( r.hint() != null ) fields.put( "prompt", r.hint() ) ;
        fields.put( FILE, "sha256:" + r.hash() ) ;
        return fields ;
    }

    @Override
    public Payload payload( ModelCall call ) {
        String boundary = "aster-" + UUID.randomUUID() ;
        ByteArrayOutputStream out = new ByteArrayOutputStream( call.recording().bytes().length + 1000 ) ;
        body( call, null ).properties().forEach( f -> {
            if( f.getKey().equals( FILE ) ) return ;
            text( out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + f.getKey() + "\"\r\n\r\n" + f.getValue().stringValue() + "\r\n" ) ;
        } ) ;
        text( out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + FILE + "\"; filename=\"recording\"\r\nContent-Type: "
                   + call.recording().type() + "\r\n\r\n" ) ;
        out.writeBytes( call.recording().bytes() ) ;
        text( out, "\r\n--" + boundary + "--\r\n" ) ;
        return new Payload( "multipart/form-data; boundary=" + boundary, out.toByteArray() ) ;
    }

    private static void text( ByteArrayOutputStream out, String text ) { out.writeBytes( text.getBytes( StandardCharsets.UTF_8 ) ) ; }

    @Override public Map<String, String> headers( ModelCall call ) { return Map.of() ; }

    /** Silence gives an empty text, which is a good answer. */
    @Override
    public Answer read( ModelCall call, RawReply reply ) throws CallFailedException {
        JsonNode body = Json.read( mapper, reply.body() ) ;
        String error = Json.text( body, "/error" ) ;
        // It calls that a fault of its own
        if( error.contains( "FFmpeg conversion failed" ) ) throw CallFailedException.of( FailureKind.OTHER, "The recording can't be read" ) ;
        if( reply.status() != 200 || !error.isEmpty() ) {
            throw CallFailedException.of( reply.status() >= 500 ? FailureKind.SERVER_ERROR : FailureKind.OTHER,
                                          "HTTP " + reply.status() + ( error.isEmpty() ? "" : ": " + error ) ) ;
        }
        if( !body.at( "/text" ).isString() ) throw CallFailedException.of( FailureKind.BAD_REPLY, "The reply has no text" ) ;
        // It breaks lines where it likes
        String text = Json.text( body, "/text" ).strip().replaceAll( "\\s+", " " ) ;
        long ms = Math.round( body.at( "/duration" ).asDouble( 0 ) * 1000 ) ;
        return new Answer( text, null, Answer.Usage.ofSpeech( ms ) ) ;
    }
}
