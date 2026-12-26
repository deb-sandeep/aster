package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.gateway.dao.mail.MailSecurity;
import com.sandy.aster.gateway.service.mail.MailSettingsService.Settings;
import com.sandy.aster.gateway.service.mail.MailTransport.RefusedException;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.net.ServerSocket;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MailTransportTest {

    @ParameterizedTest
    @CsvSource( { "550,No such user,true", "552,Too large,true", "421,Try later,false", "451,Try later,false",
                  "550,5.4.5 Daily sending limit exceeded,false" } )
    void onlySomeRefusalsAreFinal( int code, String message, boolean isFinal ) throws Exception {
        Exception refused = new SMTPAddressFailedException( new InternetAddress( "a@example.com" ), "RCPT TO", code, message ) ;
        assertThat( MailTransport.isFinal( new SendFailedException( "Invalid addresses", refused ) ) ).isEqualTo( isFinal ) ;
    }

    @Test
    void aServerThatCannotBeReachedIsNotTheFaultOfTheMail() throws Exception {
        int port ;
        try( ServerSocket s = new ServerSocket( 0 ) ) { port = s.getLocalPort() ; }
        assertThatThrownBy( () -> new MailTransport( new MailProperties( null, null, null, true ) ).send( settings( port ), mail() ) )
                .isInstanceOfSatisfying( RefusedException.class, e -> assertThat( e.isFinal() ).isFalse() ) ;
    }

    @Test
    void inDevelopmentNothingGetsOut() throws Exception {
        MimeMessage mail = mail() ;
        new MailTransport( new MailProperties( null, null, null, false ) ).send( settings( 1 ), mail ) ;
        assertThat( mail.getAllRecipients() ).containsExactly( new InternetAddress( "to@example.com" ) ) ;
        assertThat( mail.getFrom()[ 0 ].toString() ).isEqualTo( "Aster <from@example.com>" ) ;
    }

    private Settings settings( int port ) {
        return new Settings( true, "127.0.0.1", port, MailSecurity.STARTTLS, "from@example.com", "x", null, "Aster",
                             "to@example.com", null, true, 0 ) ;
    }

    private MimeMessage mail() throws MessagingException {
        return MailMessages.make( new MailDraft( null, "S", "T", null, List.of(), List.of(), null ), null ) ;
    }
}
