package com.sandy.aster.aihub.service.schedule;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** What goes on in the hub at one moment. Names, states and numbers only, never content. */
public record LiveView( Instant at, String stopped, int waitingTotal, int runningTotal, BigDecimal paidToday, List<GatewayView> gateways,
                        List<ModelView> models, List<RunView> running, List<WaitView> waiting, List<EndView> ended, List<MinuteView> minutes ) {

    public record HoldView( String kind, String reason, Instant until ) {}

    public record GatewayView( String name, boolean enabled, int running, int max, HoldView hold ) {}

    public record ModelView( String name, String displayName, String gateway, String tier, boolean enabled, int running, int max, int waiting,
                             int today, int perDay, Long averageMs, boolean passthrough, HoldView hold ) {}

    public record RunView( long job, String app, String root, String purpose, String model, String tier, int attempt, Instant since ) {}

    public record WaitView( long job, String app, String root, String purpose, String due, String model, String held, int attempts, Instant since ) {}

    public record StepView( String model, String outcome ) {}

    public record EndView( long job, Instant at, String app, String root, String purpose, String state, String model, String tier,
                           boolean fromCache, long elapsedMs, Integer tokens, BigDecimal cost, List<StepView> steps ) {}

    /** Attempts that began in one minute. */
    public record MinuteView( Instant minute, int onLocal, int free, int paid, int failed ) {}
}
