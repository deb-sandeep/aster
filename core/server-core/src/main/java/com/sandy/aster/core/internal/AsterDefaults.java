package com.sandy.aster.core.internal;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.system.ApplicationHome;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Checks the required settings and supplies defaults for every Aster server.
 * The defaults have the lowest precedence, so any other source overrides
 * them. Runs before logging starts, since it decides where the log goes.
 */
public class AsterDefaults implements EnvironmentPostProcessor, Ordered {

    public static final String DEV_PROFILE = "dev" ;

    private static final String LINE =
            "%d{yyyy-MM-dd HH:mm:ss.SSS} %-5level [%X{requestId:-}] %logger{0} - %msg%n" ;

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE ;
    }

    @Override
    public void postProcessEnvironment( ConfigurableEnvironment env, SpringApplication app ) {

        String appId = require( env, "aster.app-id" ) ;
        Path home = Path.of( require( env, "aster.home" ) ) ;
        boolean dev = env.acceptsProfiles( Profiles.of( DEV_PROFILE ) ) ;

        if( dev && isReleased( app.getMainApplicationClass(), home ) ) {
            throw new IllegalStateException(
                    "The '" + DEV_PROFILE + "' profile can't be used by a deployed server" ) ;
        }

        Map<String, Object> defaults = new HashMap<>() ;
        defaults.put( "spring.application.name", appId ) ;
        defaults.put( "server.address", "127.0.0.1" ) ;
        defaults.put( "server.shutdown", "graceful" ) ;
        // launchd kills the process after 30 seconds
        defaults.put( "spring.lifecycle.timeout-per-shutdown-phase", "20s" ) ;
        defaults.put( "logging.file.name", home.resolve( "logs" ).resolve( appId )
                                               .resolve( "app.log" ).toString() ) ;
        defaults.put( "logging.pattern.file", LINE ) ;
        defaults.put( "logging.pattern.console", LINE ) ;
        defaults.put( "logging.console.enabled", Boolean.toString( dev ) ) ;
        defaults.put( "logging.logback.rollingpolicy.max-file-size", "10MB" ) ;
        defaults.put( "logging.logback.rollingpolicy.max-history", "14" ) ;
        defaults.put( "logging.logback.rollingpolicy.total-size-cap", "200MB" ) ;
        addDatabaseDefaults( defaults ) ;
        env.getPropertySources().addLast( new MapPropertySource( "asterDefaults", defaults ) ) ;
    }

    private void addDatabaseDefaults( Map<String, Object> defaults ) {
        defaults.put( "spring.datasource.hikari.maximum-pool-size", "5" ) ;
        defaults.put( "spring.jpa.open-in-view", "false" ) ;
        defaults.put( "spring.jpa.hibernate.ddl-auto", "none" ) ;
        // Named, so that MySQL and MariaDB get the same SQL
        defaults.put( "spring.jpa.database-platform", "org.hibernate.dialect.MySQLDialect" ) ;
        defaults.put( "spring.jpa.properties.hibernate.jdbc.time_zone", "UTC" ) ;
        // An application may start on a schema that already has tables
        defaults.put( "spring.flyway.baseline-on-migrate", "true" ) ;
        defaults.put( "spring.flyway.baseline-version", "0" ) ;
        defaults.put( "spring.quartz.properties.org.quartz.threadPool.threadCount", "4" ) ;
    }

    private String require( ConfigurableEnvironment env, String name ) {
        String value = env.getProperty( name ) ;
        if( value == null || value.isBlank() ) {
            throw new IllegalStateException( "Required setting '" + name + "' is missing" ) ;
        }
        return value ;
    }

    private boolean isReleased( Class<?> mainClass, Path home ) {
        // The jar or folder the server runs from. Always null in unit tests.
        File source = new ApplicationHome( mainClass ).getSource() ;
        return source != null && isUnder( source.toPath(), home.resolve( "apps" ) ) ;
    }

    static boolean isUnder( Path path, Path folder ) {
        return realPath( path ).startsWith( realPath( folder ) ) ;
    }

    // Follows links, since a server is started through its 'current' link
    private static Path realPath( Path path ) {
        try {
            return Files.exists( path ) ? path.toRealPath() : path.toAbsolutePath().normalize() ;
        }
        catch( IOException e ) {
            return path.toAbsolutePath().normalize() ;
        }
    }
}
