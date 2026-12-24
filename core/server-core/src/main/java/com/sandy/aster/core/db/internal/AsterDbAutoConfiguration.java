package com.sandy.aster.core.db.internal;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Adds core's entities and repositories to those of the application, and
 * runs core's migrations first.
 */
@AutoConfiguration( before = FlywayAutoConfiguration.class )
@AutoConfigurationPackage( basePackages = "com.sandy.aster.core" )
public class AsterDbAutoConfiguration {

    @Bean
    CoreMigration asterCoreMigration() {
        return new CoreMigration() ;
    }
}
