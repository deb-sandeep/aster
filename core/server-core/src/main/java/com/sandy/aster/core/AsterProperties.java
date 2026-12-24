package com.sandy.aster.core;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.util.Set;

/**
 * @param appId The application's ID, as in its app.json
 * @param home  Root folder for logs, data and status files
 * @param dev   Development settings, used only with the dev profile
 */
@ConfigurationProperties( "aster" )
public record AsterProperties( String appId, Path home, Dev dev ) {

    public record Dev( DevUser user ) {}

    public record DevUser( long id, String loginName, Set<String> roles ) {}
}
