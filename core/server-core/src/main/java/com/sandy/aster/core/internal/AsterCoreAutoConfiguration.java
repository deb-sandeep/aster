package com.sandy.aster.core.internal;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.api.internal.ApiExceptionHandler;
import com.sandy.aster.core.log.internal.RequestIdFilter;
import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.core.security.internal.HeaderCurrentUser;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import java.util.Set;

@AutoConfiguration
@EnableConfigurationProperties( AsterProperties.class )
public class AsterCoreAutoConfiguration {

    @Bean
    ApiExceptionHandler asterApiExceptionHandler() {
        return new ApiExceptionHandler() ;
    }

    @Bean
    RequestIdFilter asterRequestIdFilter() {
        return new RequestIdFilter() ;
    }

    @Bean
    CurrentUser asterCurrentUser( AsterProperties props, Environment env ) {
        return new HeaderCurrentUser( devUser( props, env ) ) ;
    }

    private AsterUser devUser( AsterProperties props, Environment env ) {
        boolean dev = env.acceptsProfiles( Profiles.of( AsterDefaults.DEV_PROFILE ) ) ;
        if( !dev || props.dev() == null || props.dev().user() == null ) return null ;

        AsterProperties.DevUser user = props.dev().user() ;
        return new AsterUser( user.id(), user.loginName(),
                              user.roles() == null ? Set.of() : Set.copyOf( user.roles() ) ) ;
    }
}
