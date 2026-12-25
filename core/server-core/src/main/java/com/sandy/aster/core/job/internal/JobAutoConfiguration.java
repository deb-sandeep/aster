package com.sandy.aster.core.job.internal;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.security.CurrentUser;
import org.quartz.Scheduler;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

@AutoConfiguration
@EnableConfigurationProperties( JobsProperties.class )
public class JobAutoConfiguration {

    @Bean
    JobRunner asterJobRunner( JobsProperties props, AsterProperties aster, JobRunRepo runRepo,
                              JobStateRepo stateRepo, PlatformTransactionManager txManager,
                              Scheduler scheduler, ConfigurableListableBeanFactory beans,
                              ObjectMapper mapper ) {
        return new JobRunner( props, aster, runRepo, stateRepo, txManager, scheduler, beans, mapper ) ;
    }

    @Bean
    JobStopper asterJobStopper( JobRunner runner ) {
        return new JobStopper( runner ) ;
    }

    @Bean
    JobAPIs asterJobAPIs( JobRunner runner, JobRunRepo repo, CurrentUser currentUser ) {
        return new JobAPIs( runner, new JobHistory( repo ), currentUser ) ;
    }
}
