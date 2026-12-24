package com.sandy.aster.core.db.internal;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

/** Database defaults, with the lowest precedence. */
public class DbDefaults implements EnvironmentPostProcessor, Ordered {

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE ;
    }

    @Override
    public void postProcessEnvironment( ConfigurableEnvironment env, SpringApplication app ) {
        env.getPropertySources().addLast( new MapPropertySource( "asterDbDefaults", Map.of(
                "spring.datasource.hikari.maximum-pool-size", "5",
                "spring.jpa.open-in-view", "false",
                "spring.jpa.hibernate.ddl-auto", "none",
                // Named, so that MySQL and MariaDB get the same SQL
                "spring.jpa.database-platform", "org.hibernate.dialect.MySQLDialect",
                "spring.jpa.properties.hibernate.jdbc.time_zone", "UTC",
                // An application may start on a schema that already has tables
                "spring.flyway.baseline-on-migrate", "true",
                "spring.flyway.baseline-version", "0",
                "spring.quartz.properties.org.quartz.threadPool.threadCount", "4"
        ) ) ) ;
    }
}
