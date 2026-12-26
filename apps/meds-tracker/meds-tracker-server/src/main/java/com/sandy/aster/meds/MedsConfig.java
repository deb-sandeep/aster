package com.sandy.aster.meds;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class MedsConfig {

    /** What day it is. Tests have another one. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone() ;
    }
}
