package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.gateway.dao.mail.MailSecurity;
import com.sandy.aster.gateway.dao.mail.MailSetting;
import com.sandy.aster.gateway.dao.mail.repo.MailSettingRepo;
import com.sandy.aster.gateway.service.audit.AuditService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** How mails are sent, and to whom. */
@Slf4j
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties( MailProperties.class )
public class MailSettingsService {

    private static final int KEEP_DAYS = 365 ;
    private static final int MAX_KEEP_DAYS = 3650 ;
    private static final int TLS_PORT = 465 ;
    private static final int STARTTLS_PORT = 587 ;
    private static final String ADDRESS = "[^\\s@<>,;:\"()\\[\\]\\\\]+@[^\\s@<>,;:\"()\\[\\]\\\\]+" ;
    private static final String HOST = "[A-Za-z0-9]([A-Za-z0-9.-]*[A-Za-z0-9])?" ;

    /**
     * @param password Null to keep the one that is saved. Never given to a caller of the API
     * @param from     Null to use the login
     */
    public record Settings( boolean enabled, String host, int port, MailSecurity security, String username,
                            String password, String from, String fromName, String recipient, String publicUrl,
                            boolean alertsEnabled, int keepDays ) {

        /** Whether there is all that sending needs. */
        public boolean isComplete() {
            return isSet( host ) && isSet( username ) && isSet( password ) && isSet( recipient ) ;
        }

        public String sender() {
            return isSet( from ) ? from : username ;
        }

        @Override
        public String toString() {
            return "Settings of " + host ;
        }
    }

    private static final Settings NONE = new Settings( true, "", STARTTLS_PORT, MailSecurity.STARTTLS, "", null, null,
                                                       "Aster", "", null, true, KEEP_DAYS ) ;

    private final MailSettingRepo repo ;
    private final SecretBox secrets ;
    private final MailProperties props ;
    private final Environment env ;
    private final AuditService audit ;

    // Read before every mail, and seldom changed
    private volatile Settings current ;

    /** Takes over what the external configuration had, before there was a page. */
    @PostConstruct
    void importOnce() {
        String host = env.getProperty( "spring.mail.host" ) ;
        if( repo.existsById( MailSetting.ONLY_ID ) || !isSet( host ) || props.to().isEmpty() ) return ;
        int port = env.getProperty( "spring.mail.port", Integer.class, STARTTLS_PORT ) ;
        save( new Settings( true, host, port, port == TLS_PORT ? MailSecurity.TLS : MailSecurity.STARTTLS,
                            env.getProperty( "spring.mail.username", "" ), env.getProperty( "spring.mail.password" ),
                            props.from(), "Aster", props.to().getFirst(), props.publicUrl(), true, KEEP_DAYS ) ) ;
        log.info( "Took over the mail settings from the configuration. From now on, those in Admin > Mail count" ) ;
    }

    public Settings get() {
        Settings s = current ;
        if( s == null ) {
            s = repo.findById( MailSetting.ONLY_ID ).map( this::read ).orElse( NONE ) ;
            current = s ;
        }
        return s ;
    }

    /** What to send with, or empty if it isn't set up or turned off. */
    public Optional<Settings> getReady() {
        return Optional.of( get() ).filter( s -> s.enabled() && s.isComplete() ) ;
    }

    public void change( Settings s ) {
        save( complete( s ) ) ;
        audit.record( "MAIL_SETTINGS", "mail", ( s.enabled() ? "On, " : "Off, " ) + s.host() + ":" + s.port() ) ;
    }

    /**
     * Checks the settings from the page, and adds the saved password if they
     * have none. Not for another server or login, or anybody at the page could
     * have it sent to a server of their own.
     */
    public Settings complete( Settings s ) {
        Settings clean = new Settings( s.enabled(), strip( s.host() ), s.port(), s.security(), strip( s.username() ),
                                       isSet( s.password() ) ? s.password().strip() : null, emptyToNull( s.from() ),
                                       emptyToNull( s.fromName() ), strip( s.recipient() ), emptyToNull( s.publicUrl() ),
                                       s.alertsEnabled(), s.keepDays() ) ;
        List<String> problems = problemsOf( clean ) ;
        if( !problems.isEmpty() ) throw new InvalidRequestException( String.join( ". ", problems ), problems ) ;
        if( clean.password() != null ) return clean ;

        Settings saved = get() ;
        boolean isSameLogin = clean.host().equalsIgnoreCase( saved.host() ) && clean.port() == saved.port() &&
                              clean.security() == saved.security() && clean.username().equals( saved.username() ) ;
        if( !isSameLogin || saved.password() == null ) {
            throw new InvalidRequestException( "Enter the password. It is needed again when the server or login changes" ) ;
        }
        return withPassword( clean, saved.password() ) ;
    }

    private List<String> problemsOf( Settings s ) {
        List<String> problems = new ArrayList<>() ;
        if( !s.host().matches( HOST ) ) problems.add( "The mail server isn't a host name" ) ;
        if( s.port() < 1 || s.port() > 65535 ) problems.add( "The port isn't valid" ) ;
        if( s.security() == null ) problems.add( "Choose how the connection is encrypted" ) ;
        if( s.username().isEmpty() ) problems.add( "The login is missing" ) ;
        if( !s.recipient().matches( ADDRESS ) ) problems.add( "The recipient isn't a mail address" ) ;
        if( !Objects.toString( s.sender() ).matches( ADDRESS ) ) problems.add( "Enter the sender's address, since the login isn't one" ) ;
        if( s.fromName() != null && ( s.fromName().length() > 100 || s.fromName().matches( ".*\\p{Cntrl}.*" ) ) ) {
            problems.add( "The sender's name isn't valid" ) ;
        }
        if( s.publicUrl() != null && !isWebAddress( s.publicUrl() ) ) problems.add( "The address of Aster must begin with https://" ) ;
        if( s.keepDays() < 0 || s.keepDays() > MAX_KEEP_DAYS ) problems.add( "Mails can be kept for up to " + MAX_KEEP_DAYS + " days" ) ;
        return problems ;
    }

    private boolean isWebAddress( String url ) {
        try {
            URI uri = URI.create( url ) ;
            return List.of( "http", "https" ).contains( uri.getScheme() ) && uri.getHost() != null && url.length() <= 255 ;
        }
        catch( IllegalArgumentException e ) {
            return false ;
        }
    }

    private void save( Settings s ) {
        MailSetting row = repo.findById( MailSetting.ONLY_ID ).orElseGet( MailSetting::new ) ;
        row.setId( MailSetting.ONLY_ID ) ;
        row.setEnabled( s.enabled() ) ;
        row.setHost( s.host() ) ;
        row.setPort( s.port() ) ;
        row.setSecurity( s.security() ) ;
        row.setUsername( s.username() ) ;
        row.setPasswordEncrypted( isSet( s.password() ) ? secrets.encrypt( s.password() ) : null ) ;
        row.setFromAddress( s.from() ) ;
        row.setFromName( s.fromName() ) ;
        row.setRecipient( s.recipient() ) ;
        row.setPublicUrl( s.publicUrl() ) ;
        row.setAlertsEnabled( s.alertsEnabled() ) ;
        row.setKeepDays( s.keepDays() ) ;
        row.setUpdatedAt( Instant.now() ) ;
        repo.save( row ) ;
        current = null ;
    }

    private Settings read( MailSetting r ) {
        return new Settings( r.isEnabled(), r.getHost(), r.getPort(), r.getSecurity(), r.getUsername(),
                             secrets.decrypt( r.getPasswordEncrypted() ).orElse( null ), r.getFromAddress(),
                             r.getFromName(), r.getRecipient(), r.getPublicUrl(), r.isAlertsEnabled(), r.getKeepDays() ) ;
    }

    private Settings withPassword( Settings s, String password ) {
        return new Settings( s.enabled(), s.host(), s.port(), s.security(), s.username(), password, s.from(),
                             s.fromName(), s.recipient(), s.publicUrl(), s.alertsEnabled(), s.keepDays() ) ;
    }

    private static boolean isSet( String s ) {
        return s != null && !s.isBlank() ;
    }

    private static String strip( String s ) {
        return s == null ? "" : s.strip() ;
    }

    private static String emptyToNull( String s ) {
        return isSet( s ) ? s.strip() : null ;
    }
}
