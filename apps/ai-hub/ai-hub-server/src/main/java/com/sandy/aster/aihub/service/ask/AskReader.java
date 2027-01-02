package com.sandy.aster.aihub.service.ask;

import com.sandy.aster.aihub.service.provider.Recording;
import com.sandy.aster.aihub.service.ask.Ask.ImageData;
import com.sandy.aster.aihub.service.audit.TrafficFiles;
import com.sandy.aster.aihub.service.provider.Message;
import com.sandy.aster.aihub.service.provider.Message.Image;
import com.sandy.aster.aihub.service.provider.Message.Role;
import com.sandy.aster.core.api.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Checks what applications send. Each refusal names the field. */
@Component
@RequiredArgsConstructor
public class AskReader {

    static final int MAX_BYTES = 20_000_000 ;

    private static final int MAX_MESSAGES = 1000 ;
    private static final String STORED = "sha256:" ;
    private static final Set<String> FIELDS = Set.of( "root", "prompt", "images", "messages", "schema", "when", "purpose", "ref", "id",
                                                      "follows", "notModel", "model", "fresh" ) ;
    private static final String AUDIO = "audio" ;
    // Whisper reads only the last 224 tokens of it
    private static final int MAX_HINT = 1000 ;
    private static final Set<String> SPEECH_FIELDS = Set.of( "root", "hint", "language", "purpose", "ref", "id" ) ;
    private static final Set<String> MESSAGE_FIELDS = Set.of( "role", "text", "images" ) ;
    private static final Set<String> IMAGE_FIELDS = Set.of( "type", "data" ) ;
    // Nothing that a browser would run when the audit shows it
    private static final Set<String> IMAGE_TYPES = Set.of( "image/png", "image/jpeg", "image/webp", "image/gif" ) ;

    /** Turns what stands for an image into the image. */
    private interface ImageSource { Image get( String type, String data, String at ) throws IOException ; }

    private final ObjectMapper mapper ;
    private final ReplyCheck replyCheck ;
    private final TrafficFiles files ;

    /** @return The body, which is JSON */
    public JsonNode body( InputStream in ) throws IOException {
        byte[] bytes = in.readNBytes( MAX_BYTES + 1 ) ;
        if( bytes.length > MAX_BYTES ) throw HubException.tooLarge() ;
        try {
            JsonNode body = mapper.readTree( bytes ) ;
            if( body != null && body.isObject() ) return body ;
        }
        catch( JacksonException e ) {
            throw new InvalidRequestException( "The request isn't valid JSON, near line " + ( e.getLocation() == null ? "?" : e.getLocation().getLineNr() ) ) ;
        }
        throw new InvalidRequestException( "The request must be a JSON object" ) ;
    }

    public Ask read( JsonNode body ) {
        onlyKnown( body, FIELDS, "" ) ;
        Map<String, ImageData> images = new LinkedHashMap<>() ;
        ObjectNode stored = (ObjectNode)body.deepCopy() ;
        List<Message> messages = messages( body, ( type, data, at ) -> newImage( type, data, at, images ) ) ;
        hideImages( stored ) ;
        JsonNode schema = body.get( "schema" ) ;
        if( schema != null && schema.isNull() ) schema = null ;
        if( schema != null ) replyCheck.checkSchema( schema ) ;
        Long follows = null ;
        if( has( body, "follows" ) ) {
            if( !body.get( "follows" ).isIntegralNumber() ) throw bad( "follows", "must be the ID of a job" ) ;
            follows = body.get( "follows" ).longValue() ;
        }
        boolean notModel = flag( body, "notModel" ) ;
        if( notModel && follows == null ) throw bad( "notModel", "needs the earlier job in 'follows'" ) ;
        String root = text( body, "root", 64 ) ;
        if( root == null ) throw bad( "root", "is missing" ) ;
        return new Ask( root, messages, schema, due( body ), text( body, "purpose", 50 ), text( body, "ref", 100 ), text( body, "id", 100 ),
                        follows, notModel, text( body, "model", 128 ), flag( body, "fresh" ), stored, images, null ) ;
    }

    /** Checks what goes with a recording, whether it is there already or will be spoken. */
    public Speech speech( JsonNode body ) {
        onlyKnown( body, SPEECH_FIELDS, "" ) ;
        String root = text( body, "root", 64 ) ;
        if( root == null ) throw bad( "root", "is missing" ) ;
        String language = text( body, "language", 10 ) ;
        if( language != null && !language.matches( "auto|[a-z]{2,3}" ) ) throw bad( "language", "must be a code such as en, or auto" ) ;
        return new Speech( root, text( body, "hint", MAX_HINT ), language, text( body, "purpose", 50 ), text( body, "ref", 100 ), text( body, "id", 100 ) ) ;
    }

    public Ask readRecording( Speech s, byte[] sound, boolean fresh ) {
        if( sound.length == 0 ) throw bad( "audio", "is missing" ) ;
        if( sound.length > MAX_BYTES ) throw HubException.tooLarge() ;
        // Callers often don't know it, and browsers open what the audit has by its type
        String type = SoundType.of( sound ).orElseThrow( () -> bad( "audio", "must be a WAV, MP3, MP4, Ogg, FLAC or WebM file" ) ) ;
        String hash = TrafficFiles.hash( sound ) ;
        ObjectNode stored = mapper.createObjectNode() ;
        stored.put( "root", s.root() ) ;
        put( stored, "hint", s.hint() ) ;
        put( stored, "language", s.language() ) ;
        put( stored, "purpose", s.purpose() ) ;
        put( stored, "ref", s.ref() ) ;
        put( stored, "id", s.id() ) ;
        if( fresh ) stored.put( "fresh", true ) ;
        stored.putObject( AUDIO ).put( "type", type ).put( "data", STORED + hash ) ;
        return new Ask( s.root(), List.of(), null, Due.NOW, s.purpose(), s.ref(), s.id(), null, false, null, fresh, stored,
                        Map.of( hash, new ImageData( type, sound ) ), new Recording( type, hash, sound, s.hint(), s.language() ) ) ;
    }

    private static void put( ObjectNode node, String field, String value ) { if( value != null ) node.put( field, value ) ; }

    /** Whether a stored request is for a recording. */
    public boolean hasRecording( JsonNode stored ) { return stored.hasNonNull( AUDIO ) ; }

    public Recording readStoredRecording( JsonNode stored ) throws IOException {
        String hash = stored.get( AUDIO ).get( "data" ).stringValue().substring( STORED.length() ) ;
        return new Recording( stored.get( AUDIO ).get( "type" ).stringValue(), hash, files.readImage( hash ), text( stored, "hint", MAX_HINT ),
                              text( stored, "language", 10 ) ) ;
    }

    /** The messages of a stored request, with the images from their files. */
    public List<Message> readStored( JsonNode stored ) throws IOException {
        try {
            return messages( stored, ( type, data, at ) -> {
                String hash = data.substring( STORED.length() ) ;
                return new Image( type, hash, Base64.getEncoder().encodeToString( files.readImage( hash ) ) ) ;
            } ) ;
        }
        catch( UncheckedImageException e ) {
            throw e.getCause() ;
        }
    }

    private List<Message> messages( JsonNode body, ImageSource source ) {
        boolean single = has( body, "prompt" ) ;
        boolean many = has( body, "messages" ) ;
        if( single == many ) throw bad( "prompt", "is needed, or 'messages', and not both" ) ;
        if( single ) return List.of( new Message( Role.USER, text( body, "prompt", MAX_BYTES ), images( body, "images", source ) ) ) ;
        if( has( body, "images" ) ) throw bad( "images", "belongs to a message" ) ;
        JsonNode list = body.get( "messages" ) ;
        if( !list.isArray() || list.isEmpty() || list.size() > MAX_MESSAGES ) throw bad( "messages", "must be a list of 1 to " + MAX_MESSAGES + " messages" ) ;
        List<Message> messages = new ArrayList<>() ;
        for( int i = 0 ; i < list.size() ; i++ ) {
            String at = "messages[" + i + "]" ;
            JsonNode m = list.get( i ) ;
            if( !m.isObject() ) throw bad( at, "must be an object" ) ;
            onlyKnown( m, MESSAGE_FIELDS, at + "." ) ;
            Role role = role( m, at ) ;
            if( !has( m, "text" ) || !m.get( "text" ).isString() ) throw bad( at + ".text", "is missing" ) ;
            messages.add( new Message( role, m.get( "text" ).stringValue(), images( m, at + ".images", source ) ) ) ;
        }
        if( messages.getLast().role() != Role.USER ) throw bad( "messages", "must end with one of the user" ) ;
        return messages ;
    }

    private static Role role( JsonNode message, String at ) {
        String role = has( message, "role" ) && message.get( "role" ).isString() ? message.get( "role" ).stringValue() : "" ;
        return switch( role ) {
            case "system" -> Role.SYSTEM ;
            case "user" -> Role.USER ;
            case "assistant" -> Role.ASSISTANT ;
            default -> throw bad( at + ".role", "must be system, user or assistant" ) ;
        } ;
    }

    private static List<Image> images( JsonNode node, String at, ImageSource source ) {
        if( !has( node, "images" ) ) return List.of() ;
        JsonNode list = node.get( "images" ) ;
        if( !list.isArray() ) throw bad( at, "must be a list" ) ;
        List<Image> images = new ArrayList<>() ;
        for( int i = 0 ; i < list.size() ; i++ ) {
            String place = at + "[" + i + "]" ;
            JsonNode image = list.get( i ) ;
            if( !image.isObject() ) throw bad( place, "must be an object" ) ;
            onlyKnown( image, IMAGE_FIELDS, place + "." ) ;
            String type = has( image, "type" ) && image.get( "type" ).isString() ? image.get( "type" ).stringValue().toLowerCase( Locale.ROOT ) : "" ;
            if( !IMAGE_TYPES.contains( type ) ) throw bad( place + ".type", "must be one of " + String.join( ", ", IMAGE_TYPES.stream().sorted().toList() ) ) ;
            if( !has( image, "data" ) || !image.get( "data" ).isString() ) throw bad( place + ".data", "is missing" ) ;
            try {
                images.add( source.get( type, image.get( "data" ).stringValue(), place ) ) ;
            }
            catch( IOException e ) {
                throw new UncheckedImageException( e ) ;
            }
        }
        return images ;
    }

    private static Image newImage( String type, String data, String at, Map<String, ImageData> images ) {
        byte[] bytes ;
        try {
            bytes = Base64.getDecoder().decode( data ) ;
        }
        catch( IllegalArgumentException e ) {
            throw bad( at + ".data", "isn't Base64" ) ;
        }
        if( bytes.length == 0 ) throw bad( at + ".data", "is empty" ) ;
        String hash = TrafficFiles.hash( bytes ) ;
        images.put( hash, new ImageData( type, bytes ) ) ;
        return new Image( type, hash, null ) ;
    }

    private static void hideImages( ObjectNode body ) {
        hideImagesOf( body ) ;
        if( has( body, "messages" ) ) body.get( "messages" ).forEach( AskReader::hideImagesOf ) ;
    }

    private static void hideImagesOf( JsonNode node ) {
        if( !has( node, "images" ) ) return ;
        for( JsonNode image : node.get( "images" ) ) {
            byte[] bytes = Base64.getDecoder().decode( image.get( "data" ).stringValue() ) ;
            ( (ObjectNode)image ).put( "data", STORED + TrafficFiles.hash( bytes ) ) ;
        }
    }

    private static Due due( JsonNode body ) {
        String when = text( body, "when", 20 ) ;
        return switch( when == null ? "now" : when ) {
            case "now" -> Due.NOW ;
            case "today" -> Due.TODAY ;
            case "whenever" -> Due.WHENEVER ;
            default -> throw bad( "when", "must be now, today or whenever" ) ;
        } ;
    }

    private static boolean has( JsonNode node, String field ) { return node.hasNonNull( field ) ; }

    private static boolean flag( JsonNode body, String field ) {
        if( !has( body, field ) ) return false ;
        if( !body.get( field ).isBoolean() ) throw bad( field, "must be true or false" ) ;
        return body.get( field ).booleanValue() ;
    }

    private static String text( JsonNode body, String field, int max ) {
        if( !has( body, field ) ) return null ;
        if( !body.get( field ).isString() ) throw bad( field, "must be text" ) ;
        String value = body.get( field ).stringValue() ;
        if( value.isBlank() ) throw bad( field, "is blank" ) ;
        if( value.length() > max ) throw bad( field, "is longer than " + max + " characters" ) ;
        return value ;
    }

    private static void onlyKnown( JsonNode node, Set<String> known, String at ) {
        for( String name : node.propertyNames() ) {
            if( !known.contains( name ) ) throw new InvalidRequestException( "'" + at + name + "' isn't a field of a request" ) ;
        }
    }

    private static InvalidRequestException bad( String field, String problem ) {
        return new InvalidRequestException( "'" + field + "' " + problem ) ;
    }

    private static class UncheckedImageException extends RuntimeException {
        UncheckedImageException( IOException cause ) { super( cause ) ; }
        @Override public synchronized IOException getCause() { return (IOException)super.getCause() ; }
    }
}
