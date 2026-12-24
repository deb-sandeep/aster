package com.sandy.aster.core.clientdata.internal;

import com.sandy.aster.core.clientdata.ClientDataStore;
import com.sandy.aster.core.security.CurrentUser;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.ObjectMapper;

@AutoConfiguration
@ConditionalOnProperty( name = "aster.clientdata.enabled", matchIfMissing = true )
public class ClientDataAutoConfiguration {

    @Bean
    ClientDataStore asterClientDataStore( ClientDataRepo repo, ObjectMapper mapper ) {
        return new ClientDataStore( repo, mapper ) ;
    }

    @Bean
    ClientDataStoreAPIs asterClientDataStoreAPIs( ClientDataStore store, CurrentUser currentUser ) {
        return new ClientDataStoreAPIs( store, currentUser ) ;
    }
}
