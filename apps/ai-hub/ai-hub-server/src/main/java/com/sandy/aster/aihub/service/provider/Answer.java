package com.sandy.aster.aihub.service.provider;

import java.math.BigDecimal;

/**
 * What a model said.
 *
 * @param reasoning Null if there was none
 * @param usage     Null if the gateway doesn't tell
 */
public record Answer( String text, String reasoning, Usage usage ) {

    /** @param cost In dollars, as reported by the gateway. Null if it doesn't */
    public record Usage( int in, int cached, int out, int reasoning, BigDecimal cost ) {}
}
