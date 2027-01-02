package com.sandy.aster.aihub.service.dictation;

import com.sandy.aster.aihub.service.dictation.Dictation.Listener;
import com.sandy.aster.aihub.service.dictation.Dictation.Result;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class DictationTest {

    /** Of 30 ms each: how loud it is, from 0 to 1. */
    private static byte[] sound( double... levels ) {
        ByteBuffer b = ByteBuffer.allocate( levels.length * 960 ).order( ByteOrder.LITTLE_ENDIAN ) ;
        for( double level : levels ) for( int i = 0 ; i < 480 ; i++ ) b.putShort( (short)( ( i % 2 == 0 ? 1 : -1 ) * level * 32000 ) ) ;
        return b.array() ;
    }

    private static double[] levels( double level, int count ) {
        double[] l = new double[ count ] ;
        java.util.Arrays.fill( l, level ) ;
        return l ;
    }

    private static double[] join( double[]... parts ) { return java.util.Arrays.stream( parts ).flatMapToDouble( java.util.Arrays::stream ).toArray() ; }

    @Test
    void knowsSpeechFromSilence() {
        assertThat( Sound.hasSpeech( sound( levels( 0, 100 ) ) ) ).isFalse() ;
        // A fan is loud, but even
        assertThat( Sound.hasSpeech( sound( levels( 0.05, 100 ) ) ) ).isFalse() ;
        assertThat( Sound.hasSpeech( sound( join( levels( 0.001, 50 ), levels( 0.1, 10 ), levels( 0.001, 50 ) ) ) ) ).isTrue() ;
        // Over the fan
        assertThat( Sound.hasSpeech( sound( join( levels( 0.02, 50 ), levels( 0.2, 50 ) ) ) ) ).isTrue() ;
        assertThat( Sound.hasSpeech( new byte[ 0 ] ) ).isFalse() ;
    }

    @Test
    void cutsInAPause() {
        // Speech with a pause from 9 to 10.2 seconds
        byte[] s = sound( join( levels( 0.2, 300 ), levels( 0.001, 40 ), levels( 0.2, 500 ) ) ) ;
        assertThat( Sound.cut( s, 8000, 22_000 ) ).isBetween( 9000, 10_200 ) ;
    }

    @Test
    void knowsWhichWordsStayed() {
        assertThat( Dictation.sameWords( "", "I do" ) ).isZero() ;
        assertThat( Dictation.sameWords( "I do not", "I do not know" ) ).isEqualTo( 8 ) ;
        assertThat( Dictation.sameWords( "the nitrate", "the nitrogen changes" ) ).isEqualTo( 3 ) ;
        assertThat( Dictation.sameWords( "the nitro", "the nitrogen" ) ).isEqualTo( 3 ) ;
        assertThat( Dictation.sameWords( "one two", "one two" ) ).isEqualTo( 7 ) ;
    }

    /** Each second says its number. Whisper would be asked for at most 24 seconds at a time. */
    @Test
    void settlesWhatIsOld() throws Exception {
        List<Integer> asked = new CopyOnWriteArrayList<>() ;
        List<String> heard = new ArrayList<>() ;
        Dictation[] d = new Dictation[ 1 ] ;
        d[ 0 ] = new Dictation( new Dictation.Writer() {
            @Override public String write( byte[] samples, String before ) {
                asked.add( samples.length / 32 ) ;
                return before.isEmpty() ? "early" : "late" ;
            }
            @Override public Result finish( byte[] samples ) { return new Result( 7L, "all " + samples.length / 32000, null ) ; }
        }, new Listener() {
            @Override public void hears( String settled, String newest ) {
                heard.add( settled + "|" + newest ) ;
                d[ 0 ].end() ;
            }
            @Override public void done( Long job, String text ) { heard.add( job + text ) ; }
            @Override public void failed( String reason ) { heard.add( "failed" ) ; }
        } ) ;
        for( int second = 0 ; second < 40 ; second++ ) d[ 0 ].add( ByteBuffer.wrap( sound( join( levels( 0.2, 20 ), levels( 0.0005, 14 ) ) ) ) ) ;
        d[ 0 ].run() ;
        assertThat( asked ).hasSize( 2 ).allMatch( ms -> ms <= 24_000 ) ;
        assertThat( heard ).containsExactly( "early|late", "7all 40" ) ;
    }
}
