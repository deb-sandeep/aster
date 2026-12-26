package com.sandy.aster.gateway.service.alert;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Alerts by mail. The mail server itself is in spring.mail.
 *
 * @param to        Who gets them. Null or empty for no mails
 * @param from      Null to use the login name of the mail server
 * @param publicUrl How a browser reaches the gateway, for the link in a mail
 */
@ConfigurationProperties( "aster.gateway.mail" )
public record MailProperties( List<String> to, String from, String publicUrl ) {

    public MailProperties {
        to = to == null ? List.of() : List.copyOf( to ) ;
    }
}
