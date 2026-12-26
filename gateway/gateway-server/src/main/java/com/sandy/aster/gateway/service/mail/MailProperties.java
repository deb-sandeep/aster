package com.sandy.aster.gateway.service.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * The settings are on a page. The first three are only taken over from
 * configurations that are older than it.
 *
 * @param delivery Whether mails really go out. Not in development, where the
 *                 database can be a copy of the server's
 */
@ConfigurationProperties( "aster.gateway.mail" )
public record MailProperties( List<String> to, String from, String publicUrl,
                              @DefaultValue( "true" ) boolean delivery ) {

    public MailProperties {
        to = to == null ? List.of() : List.copyOf( to ) ;
    }
}
