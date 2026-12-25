package com.sandy.aster.sample.service.trouble;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/** Lets an operator see how the platform deals with a broken application. */
@Slf4j
@Component
public class TroubleMaker implements HealthIndicator {

    private static final int EXIT_CODE = 3 ;
    // Time for the answer to reach the browser
    private static final long DELAY_MS = 500 ;

    private volatile boolean isHealthy = true ;

    /** Until the next start. */
    public void becomeUnhealthy() {
        isHealthy = false ;
    }

    @Override
    public Health health() {
        return isHealthy ? Health.up().build() : Health.down().build() ;
    }

    /** Ends the process without any cleaning up. */
    public void crash() {
        Thread.ofPlatform().start( () -> {
            try {
                Thread.sleep( DELAY_MS ) ;
            }
            catch( InterruptedException e ) {
                Thread.currentThread().interrupt() ;
            }
            log.error( "Crashing because an operator asked for it" ) ;
            Runtime.getRuntime().halt( EXIT_CODE ) ;
        } ) ;
    }
}
