package com.sandy.aster.core.mail;

/**
 * Sends mails to the owner of Aster, through the gateway. It knows the address
 * and the mail server, so an application needs neither.
 * For a problem that begins and ends, use Alerts instead.
 */
public interface Mails {

    /**
     * Hands a mail to the gateway, which sends it when it can. A mail with the
     * same ID as an earlier one isn't sent again, so a job can safely be repeated.
     *
     * @throws java.io.UncheckedIOException if the mail can't be written. Then it isn't sent
     */
    void send( Mail mail ) ;
}
