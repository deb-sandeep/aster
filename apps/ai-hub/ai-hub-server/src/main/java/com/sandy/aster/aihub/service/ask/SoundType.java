package com.sandy.aster.aihub.service.ask;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** Tells from its first bytes what kind of sound a file has. */
final class SoundType {

    private SoundType() {}

    /** @return Its media type. Empty if it isn't sound that the hub knows */
    static Optional<String> of( byte[] file ) {
        String begin = new String( file, 0, Math.min( file.length, 12 ), StandardCharsets.ISO_8859_1 ) ;
        if( begin.length() < 12 ) return Optional.empty() ;
        if( begin.startsWith( "RIFF" ) && begin.endsWith( "WAVE" ) ) return Optional.of( "audio/wav" ) ;
        if( begin.startsWith( "ftyp", 4 ) ) return Optional.of( "audio/mp4" ) ;
        if( begin.startsWith( "OggS" ) ) return Optional.of( "audio/ogg" ) ;
        if( begin.startsWith( "fLaC" ) ) return Optional.of( "audio/flac" ) ;
        if( begin.startsWith( "\u001a\u0045\u00df\u00a3" ) ) return Optional.of( "audio/webm" ) ;
        // With a tag before it, or from its first frame
        if( begin.startsWith( "ID3" ) || ( file[ 0 ] & 0xff ) == 0xff && ( file[ 1 ] & 0xe0 ) == 0xe0 ) return Optional.of( "audio/mpeg" ) ;
        return Optional.empty() ;
    }
}
