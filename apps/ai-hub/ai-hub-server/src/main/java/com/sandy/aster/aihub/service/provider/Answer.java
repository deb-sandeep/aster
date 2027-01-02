package com.sandy.aster.aihub.service.provider;

import java.math.BigDecimal;

/**
 * What a model said.
 *
 * @param reasoning Null if there was none
 * @param usage     Null if the gateway doesn't tell
 */
public record Answer( String text, String reasoning, Usage usage ) {

    /** @param cost In dollars, as reported by the gateway. Null if it doesn't
     *  @param audioMs How much speech was written down. Null if it wasn't speech */
    public record Usage( int in, int cached, int out, int reasoning, BigDecimal cost, Long audioMs ) {

        public Usage( int in, int cached, int out, int reasoning, BigDecimal cost ) { this( in, cached, out, reasoning, cost, null ) ; }

        static Usage ofSpeech( long audioMs ) { return new Usage( 0, 0, 0, 0, null, audioMs ) ; }
    }
}
