package com.sandy.aster.gateway.endpoints.rest.admin.mail.vo;

import com.sandy.aster.gateway.dao.mail.MailSecurity;
import com.sandy.aster.gateway.service.mail.MailSettingsService.Settings;

/**
 * @param password    Only from the page to the server, never back
 * @param passwordSet Whether one is saved
 */
public record MailSettingsVO( boolean enabled, String host, int port, MailSecurity security, String username,
                              String password, Boolean passwordSet, String from, String fromName, String recipient,
                              String publicUrl, boolean alertsEnabled, int keepDays ) {

    public MailSettingsVO( Settings s ) {
        this( s.enabled(), s.host(), s.port(), s.security(), s.username(), null, s.password() != null, s.from(),
              s.fromName(), s.recipient(), s.publicUrl(), s.alertsEnabled(), s.keepDays() ) ;
    }

    public Settings toSettings() {
        return new Settings( enabled, host, port, security, username, password, from, fromName, recipient, publicUrl,
                             alertsEnabled, keepDays ) ;
    }

    // The default would contain the password
    @Override
    public String toString() {
        return "MailSettingsVO of " + host ;
    }
}
