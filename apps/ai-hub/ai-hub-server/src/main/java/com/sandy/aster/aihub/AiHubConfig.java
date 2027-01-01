package com.sandy.aster.aihub;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

@Configuration
public class AiHubConfig {

    /** Tests have another one. */
    @Bean
    Clock clock() { return Clock.systemDefaultZone() ; }

    @Bean
    TransactionTemplate transaction( PlatformTransactionManager manager ) { return new TransactionTemplate( manager ) ; }
}
