package com.sandy.aster.core.nvpconfig.internal;

import com.sandy.aster.core.nvpconfig.NVPManager;
import com.sandy.aster.core.security.CurrentUser;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;

@AutoConfiguration
@ConditionalOnProperty( name = "aster.nvpconfig.enabled", matchIfMissing = true )
public class NVPConfigAutoConfiguration {

    @Bean
    NVPManager asterNVPManager( NVPConfigRepo repo, PlatformTransactionManager txManager,
                                ConfigurableListableBeanFactory beans ) {
        return new NVPManagerImpl( repo, txManager, beans ) ;
    }

    @Bean
    NVPConfigAPIs asterNVPConfigAPIs( NVPManager manager, CurrentUser currentUser ) {
        return new NVPConfigAPIs( manager, currentUser ) ;
    }
}
