package com.sandy.aster.core.alert.internal;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.alert.Alerts;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.ObjectMapper;

@AutoConfiguration
public class AlertAutoConfiguration {

    @Bean
    Alerts asterAlerts( AsterProperties aster, ObjectMapper mapper ) {
        return new AlertFiles( aster.home().resolve( "alerts" ).resolve( aster.appId() ), mapper ) ;
    }
}
