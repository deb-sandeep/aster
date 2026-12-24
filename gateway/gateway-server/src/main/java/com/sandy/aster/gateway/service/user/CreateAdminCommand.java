package com.sandy.aster.gateway.service.user;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * For bin/aster-create-admin: --aster.gateway.create-admin=&lt;login name&gt;
 * makes the server do only this, and then stop.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty( "aster.gateway.create-admin" )
public class CreateAdminCommand implements ApplicationRunner {

    private final UserService users ;
    private final Environment env ;
    private final ConfigurableApplicationContext context ;

    @Override
    public void run( ApplicationArguments args ) {
        int result = 0 ;
        try {
            String name = env.getRequiredProperty( "aster.gateway.create-admin" ) ;
            String password = users.createOrRestoreAdmin( name ).password() ;
            // To the terminal only, never to the log
            System.out.println( "One-time password for " + name + ": " + password ) ;
        }
        catch( RuntimeException e ) {
            System.out.println( "Failed: " + e.getMessage() ) ;
            result = 1 ;
        }
        int code = result ;
        System.exit( SpringApplication.exit( context, () -> code ) ) ;
    }
}
