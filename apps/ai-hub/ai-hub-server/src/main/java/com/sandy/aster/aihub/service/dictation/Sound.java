package com.sandy.aster.aihub.service.dictation;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Sound that grows: one channel, 16000 samples a second, of 16 bits each with the low byte first. */
final class Sound {

    static final int RATE = 16_000 ;

    private static final int BYTES_PER_MS = RATE * 2 / 1000 ;
    private static final int FRAME_MS = 30 ;
    private static final int FRAME_BYTES = FRAME_MS * BYTES_PER_MS ;
    // Quieter than any speech into a microphone. Full volume is 1
    private static final double SILENCE = 0.003 ;
    // How much louder than the background speech must be
    private static final double LOUDER = 3 ;
    private static final int SPEECH_FRAMES = 5 ;
    private static final int PAUSE_FRAMES = 10 ;

    private byte[] bytes = new byte[ 10_000 * BYTES_PER_MS ] ;
    private int length ;

    /** @return False if it would become longer than that. Nothing is added then */
    synchronized boolean add( ByteBuffer chunk, int maxMs ) {
        int added = chunk.remaining() ;
        if( length + added > maxMs * BYTES_PER_MS ) return false ;
        if( length + added > bytes.length ) bytes = Arrays.copyOf( bytes, Math.max( bytes.length * 2, length + added ) ) ;
        chunk.get( bytes, length, added ) ;
        length += added ;
        return true ;
    }

    synchronized int ms() { return length / BYTES_PER_MS ; }

    /** @return The samples between two moments */
    synchronized byte[] part( int fromMs, int toMs ) {
        return Arrays.copyOfRange( bytes, fromMs * BYTES_PER_MS, Math.min( toMs * BYTES_PER_MS, length & ~1 ) ) ;
    }

    static byte[] wav( byte[] samples ) {
        return ByteBuffer.allocate( 44 + samples.length ).order( ByteOrder.LITTLE_ENDIAN )
                .put( ascii( "RIFF" ) ).putInt( 36 + samples.length ).put( ascii( "WAVEfmt " ) ).putInt( 16 ).putShort( (short)1 ).putShort( (short)1 )
                .putInt( RATE ).putInt( RATE * 2 ).putShort( (short)2 ).putShort( (short)16 ).put( ascii( "data" ) ).putInt( samples.length )
                .put( samples ).array() ;
    }

    private static byte[] ascii( String s ) { return s.getBytes( StandardCharsets.US_ASCII ) ; }

    /** Without this, Whisper hears words such as "Thank you" in silence. */
    static boolean hasSpeech( byte[] samples ) {
        double[] levels = levels( samples ) ;
        double limit = limit( levels ) ;
        return Arrays.stream( levels ).filter( l -> l > limit ).count() >= SPEECH_FRAMES ;
    }

    /**
     * Where to cut, so that no word is cut.
     *
     * @return Milliseconds to the middle of the last pause between two moments, or to the quietest one if nobody paused
     */
    static int cut( byte[] samples, int fromMs, int toMs ) {
        double[] levels = levels( samples ) ;
        double limit = limit( levels ) ;
        int from = fromMs / FRAME_MS ;
        int to = Math.min( toMs / FRAME_MS, levels.length ) ;
        int quiet = 0 ;
        for( int i = to - 1 ; i >= from ; i-- ) {
            quiet = levels[ i ] <= limit ? quiet + 1 : 0 ;
            if( quiet == PAUSE_FRAMES ) return ( i + PAUSE_FRAMES / 2 ) * FRAME_MS ;
        }
        int best = from ;
        for( int i = from ; i < to ; i++ ) if( levels[ i ] < levels[ best ] ) best = i ;
        return best * FRAME_MS ;
    }

    /** What is louder is speech. The quietest tenth counts as background. */
    private static double limit( double[] levels ) {
        if( levels.length == 0 ) return SILENCE ;
        double[] sorted = levels.clone() ;
        Arrays.sort( sorted ) ;
        // Somebody who speaks without a pause would be the background otherwise
        double loud = sorted[ (int)( ( sorted.length - 1 ) * 0.95 ) ] ;
        return Math.max( SILENCE, Math.min( sorted[ sorted.length / 10 ] * LOUDER, Math.max( loud / LOUDER, sorted[ 0 ] * LOUDER ) ) ) ;
    }

    private static double[] levels( byte[] samples ) {
        ByteBuffer b = ByteBuffer.wrap( samples ).order( ByteOrder.LITTLE_ENDIAN ) ;
        double[] levels = new double[ samples.length / FRAME_BYTES ] ;
        for( int i = 0 ; i < levels.length ; i++ ) {
            double sum = 0 ;
            for( int k = 0 ; k < FRAME_BYTES ; k += 2 ) {
                double s = b.getShort( i * FRAME_BYTES + k ) / 32768.0 ;
                sum += s * s ;
            }
            levels[ i ] = Math.sqrt( sum / ( FRAME_BYTES / 2 ) ) ;
        }
        return levels ;
    }
}
