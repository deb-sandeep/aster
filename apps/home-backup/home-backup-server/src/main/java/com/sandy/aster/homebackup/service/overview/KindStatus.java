package com.sandy.aster.homebackup.service.overview;

import java.time.Instant;

/**
 * @param headline    One line for people
 * @param lastSuccess Null if there was none
 * @param bytes       What the backup takes on the disk. Null if unknown
 */
public record KindStatus( State state, String headline, Instant lastSuccess, Long bytes ) {

    /** WAITING has something new, whose first backup is still to come */
    public enum State { OK, FAILED, STALE, NEVER, WAITING, NOT_CONFIGURED }

    public static KindStatus notConfigured() {
        return new KindStatus( State.NOT_CONFIGURED, "Not set up on this server", null, null ) ;
    }
}
