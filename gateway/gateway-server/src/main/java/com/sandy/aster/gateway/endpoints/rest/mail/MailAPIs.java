package com.sandy.aster.gateway.endpoints.rest.mail;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.dao.mail.Mail;
import com.sandy.aster.gateway.dao.mail.MailState;
import com.sandy.aster.gateway.dao.mail.SenderKind;
import com.sandy.aster.gateway.service.mail.MailDraft;
import com.sandy.aster.gateway.service.mail.MailService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/** For other systems at home, with a key. Aster's applications leave files instead. */
@RestController
@RequestMapping( "/Mail" )
@RequiredArgsConstructor
public class MailAPIs {

    public record QueuedVO( long id, MailState state ) {}

    private final MailService mails ;

    /** 202, since it is saved but not sent yet. */
    @PostMapping( consumes = MediaType.MULTIPART_FORM_DATA_VALUE )
    public ResponseEntity<AR<QueuedVO>> send( @RequestAttribute( MailKeyInterceptor.KEY_NAME ) String keyName,
                                              HttpServletRequest request ) throws IOException {
        MailForm form = MailForm.read( request ) ;
        Mail mail = mails.queue( SenderKind.KEY, keyName,
                                 new MailDraft( form.field( "id" ), form.field( "subject" ), form.field( "text" ),
                                                form.field( "html" ), form.files( "inline" ), form.files( "attachment" ), null ) ) ;
        return ResponseEntity.status( HttpStatus.ACCEPTED )
                .body( AR.success( new QueuedVO( mail.getId(), mail.getState() ) ).getBody() ) ;
    }
}
