package com.sandy.aster.aihub.service.dictation;

import lombok.extern.slf4j.Slf4j;

import java.nio.ByteBuffer;
import java.time.Duration;

/**
 * One person who speaks. What was heard so far is written down again and
 * again, so that the text grows while they speak. At the end, the whole
 * recording becomes a job like any other.
 */
@Slf4j
public final class Dictation {

    /** What the browser is told. */
    public interface Listener {

        /** @param newest Words that can still change, since little was heard after them */
        void hears( String settled, String newest ) ;

        /** The last one. @param job Null if nothing was said */
        void done( Long job, String text ) ;

        /** Instead of the last one. */
        void failed( String reason ) ;
    }

    /** What the dictation needs of the hub. */
    interface Writer {

        /** @return Null if it isn't possible now, which isn't worth an error */
        String write( byte[] samples, String textBefore ) throws InterruptedException ;

        Result finish( byte[] samples ) ;
    }

    /** @param failure Null if it is good */
    record Result( Long job, String text, String failure ) {}

    public static final int MAX_SECONDS = 120 ;

    private static final int MAX_MS = MAX_SECONDS * 1000 ;
    private static final long BETWEEN_MS = 700 ;
    private static final long AFTER_FAILURE_MS = 3000 ;
    private static final int NEW_MS = 300 ;
    // Whisper hears 30 seconds at a time. What is older is settled, and not written again
    private static final int WINDOW_MS = 24_000 ;
    private static final int SETTLE_FROM_MS = 8000 ;
    private static final int SETTLE_TO_MS = 22_000 ;
    // The browser has gone without saying so, such as when an iPad is locked
    private static final long GONE_MS = 10_000 ;

    private final Sound sound = new Sound() ;
    private final Writer writer ;
    private final Listener listener ;

    private boolean ended ;
    private boolean cancelled ;
    private long heardAt = now() ;

    // Only used by its own thread
    private String settled = "" ;
    private int settledMs ;
    private String window = "" ;

    Dictation( Writer writer, Listener listener ) {
        this.writer = writer ;
        this.listener = listener ;
    }

    public synchronized void add( ByteBuffer samples ) {
        if( ended ) return ;
        heardAt = now() ;
        // What was said until then is written down, and the browser learns that it is over
        if( !sound.add( samples, MAX_MS ) ) ended = true ;
        notifyAll() ;
    }

    public synchronized void end() {
        ended = true ;
        notifyAll() ;
    }

    /** Forgets what was said. */
    public synchronized void cancel() {
        cancelled = true ;
        end() ;
    }

    void run() {
        try {
            int written = 0 ;
            long next = 0 ;
            while( awaitMore( written, next ) ) {
                int until = sound.ms() ;
                long begin = now() ;
                next = begin + ( write( until ) ? BETWEEN_MS : AFTER_FAILURE_MS ) ;
                written = until ;
            }
            if( !isCancelled() ) finish() ;
        }
        catch( InterruptedException e ) {
            Thread.currentThread().interrupt() ;
        }
        catch( RuntimeException e ) {
            log.error( "A dictation failed", e ) ;
            listener.failed( "The hub failed to write it down" ) ;
        }
    }

    /** @return False if it is over */
    private synchronized boolean awaitMore( int written, long next ) throws InterruptedException {
        while( !ended ) {
            long now = now() ;
            if( now - heardAt > GONE_MS ) ended = true ;
            else if( now >= next && sound.ms() >= written + NEW_MS ) return true ;
            else wait( Math.max( 50, Math.min( next - now, 1000 ) ) ) ;
        }
        return false ;
    }

    private synchronized boolean isCancelled() { return cancelled ; }

    private boolean write( int untilMs ) throws InterruptedException {
        byte[] samples = sound.part( settledMs, untilMs ) ;
        if( !Sound.hasSpeech( samples ) ) return true ;
        if( untilMs - settledMs > WINDOW_MS ) {
            int cut = Sound.cut( samples, SETTLE_FROM_MS, SETTLE_TO_MS ) ;
            byte[] older = sound.part( settledMs, settledMs + cut ) ;
            String text = Sound.hasSpeech( older ) ? writer.write( older, settled ) : "" ;
            if( text == null ) return false ;
            settled = join( settled, text ) ;
            settledMs += cut ;
            window = "" ;
            samples = sound.part( settledMs, untilMs ) ;
            if( !Sound.hasSpeech( samples ) ) return true ;
        }
        String text = writer.write( samples, settled ) ;
        if( text == null ) return false ;
        int same = sameWords( window, text ) ;
        window = text ;
        if( !isCancelled() ) listener.hears( join( settled, text.substring( 0, same ) ), text.substring( same ).strip() ) ;
        return true ;
    }

    private void finish() {
        byte[] samples = sound.part( 0, sound.ms() ) ;
        if( !Sound.hasSpeech( samples ) ) {
            listener.done( null, "" ) ;
            return ;
        }
        Result r = writer.finish( samples ) ;
        if( r.failure() == null ) listener.done( r.job(), r.text() ) ;
        else listener.failed( r.failure() ) ;
    }

    private static String join( String a, String b ) { return a.isEmpty() ? b : b.isEmpty() ? a : a + " " + b ; }

    /** @return How many characters of the new text are words that were there before in the same way */
    static int sameWords( String before, String after ) {
        int same = 0 ;
        int max = Math.min( before.length(), after.length() ) ;
        for( int i = 0 ; i <= max ; i++ ) {
            boolean endsBefore = i == before.length() || before.charAt( i ) == ' ' ;
            boolean endsAfter = i == after.length() || after.charAt( i ) == ' ' ;
            if( endsBefore && endsAfter ) same = i ;
            if( i == max || before.charAt( i ) != after.charAt( i ) ) break ;
        }
        return same ;
    }

    private static long now() { return Duration.ofNanos( System.nanoTime() ).toMillis() ; }
}
