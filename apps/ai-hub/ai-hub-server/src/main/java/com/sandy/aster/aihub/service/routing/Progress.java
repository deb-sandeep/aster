package com.sandy.aster.aihub.service.routing;

import java.util.Map;

/**
 * How far a job has come.
 *
 * @param pinned    The one model that it may use. Null for those of its root
 * @param excluded  A model that it may not use. Can be null
 * @param tries     Attempts that used a retry, for each model
 * @param lastModel Null before the first attempt
 * @param paid      Whether it may use paid models, now or later
 */
public record Progress( String pinned, String excluded, Map<String, Integer> tries, String lastModel, FailureKind lastKind,
                        Paid paid ) {

    /** NOT_YET: it can wait, and may pay only when its time runs out. */
    public enum Paid { YES, NOT_YET, NEVER }

    Progress restarted() { return new Progress( pinned, excluded, tries, null, null, paid ) ; }

    int triesOn( String model ) { return tries.getOrDefault( model, 0 ) ; }
}
