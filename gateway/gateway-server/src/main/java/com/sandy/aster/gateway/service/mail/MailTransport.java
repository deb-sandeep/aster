package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.gateway.dao.mail.MailSecurity;
import com.sandy.aster.gateway.service.mail.MailSettingsService.Settings;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
import org.eclipse.angus.mail.smtp.SMTPSenderFailedException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Properties;

/** Hands mails to the mail server. */
@Slf4j
@Component
@RequiredArgsConstructor
public class MailTransport {

    private static final String TIMEOUT = "10000" ;
    // The daily limit of an account. It is over tomorrow
    private static final String LIMIT_REACHED = "5.4.5" ;

    /** The mail server didn't take it. */
    public static class RefusedException extends Exception {

        private final boolean isFinal ;

        public RefusedException( String message, boolean isFinal, Throwable cause ) {
            super( message, cause ) ;
            this.isFinal = isFinal ;
        }

        /** Whether this mail will never be taken. Otherwise it is worth trying again. */
        public boolean isFinal() {
            return isFinal ;
        }
    }

    private final MailProperties props ;

    /** Whether mails really go out. If not, sending does nothing. */
    public boolean isReal() {
        return props.delivery() ;
    }

    /** Adds sender, recipient and date to the message, and sends it. */
    public void send( Settings s, MimeMessage message ) throws RefusedException {
        try {
            message.setFrom( new InternetAddress( s.sender(), s.fromName(), StandardCharsets.UTF_8.name() ) ) ;
            message.setRecipient( MimeMessage.RecipientType.TO, new InternetAddress( s.recipient() ) ) ;
            message.setSentDate( new Date() ) ;
            message.saveChanges() ;
        }
        catch( MessagingException | UnsupportedEncodingException e ) {
            throw new RefusedException( "The mail isn't valid: " + e.getMessage(), true, e ) ;
        }
        if( !isReal() ) {
            log.info( "A mail wasn't really sent, since aster.gateway.mail.delivery is false" ) ;
            return ;
        }
        try {
            senderFor( s ).send( message ) ;
        }
        catch( MailAuthenticationException e ) {
            throw new RefusedException( "The mail server refused the login: " + reasonOf( e ), false, e ) ;
        }
        catch( MailSendException e ) {
            Throwable cause = e.getFailedMessages().values().stream().findFirst().map( Throwable.class::cast ).orElse( e ) ;
            throw new RefusedException( "The mail server didn't take the mail: " + reasonOf( cause ), isFinal( cause ), e ) ;
        }
        catch( RuntimeException e ) {
            throw new RefusedException( "Sending failed: " + reasonOf( e ), false, e ) ;
        }
    }

    private JavaMailSenderImpl senderFor( Settings s ) {
        boolean isTls = s.security() == MailSecurity.TLS ;
        JavaMailSenderImpl sender = new JavaMailSenderImpl() ;
        sender.setHost( s.host() ) ;
        sender.setPort( s.port() ) ;
        sender.setUsername( s.username() ) ;
        sender.setPassword( s.password() ) ;
        Properties p = sender.getJavaMailProperties() ;
        p.setProperty( "mail.smtp.auth", "true" ) ;
        p.setProperty( "mail.smtp.ssl.enable", Boolean.toString( isTls ) ) ;
        p.setProperty( "mail.smtp.starttls.enable", Boolean.toString( !isTls ) ) ;
        p.setProperty( "mail.smtp.starttls.required", Boolean.toString( !isTls ) ) ;
        p.setProperty( "mail.smtp.ssl.checkserveridentity", "true" ) ;
        p.setProperty( "mail.smtp.connectiontimeout", TIMEOUT ) ;
        p.setProperty( "mail.smtp.timeout", TIMEOUT ) ;
        p.setProperty( "mail.smtp.writetimeout", TIMEOUT ) ;
        return sender ;
    }

    // An SMTP answer from 500 is final, below that it is temporary. No answer at all isn't about the mail
    static boolean isFinal( Throwable e ) {
        for( Throwable t = e ; t != null ; t = t.getCause() ) {
            int code = switch( t ) {
                case SMTPSendFailedException f -> f.getReturnCode() ;
                case SMTPAddressFailedException f -> f.getReturnCode() ;
                case SMTPSenderFailedException f -> f.getReturnCode() ;
                default -> 0 ;
            } ;
            if( code >= 500 ) return !String.valueOf( t.getMessage() ).contains( LIMIT_REACHED ) ;
        }
        return false ;
    }

    private static String reasonOf( Throwable e ) {
        Throwable last = e ;
        while( last.getCause() != null && last.getCause() != last ) last = last.getCause() ;
        String message = last.getMessage() == null ? last.getClass().getSimpleName() : last.getMessage() ;
        return message.replaceAll( "\\s+", " " ).strip() ;
    }
}
