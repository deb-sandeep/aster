package com.sandy.aster.gateway.endpoints.rest.admin.mail.vo;

import com.sandy.aster.gateway.dao.mail.Mail;
import com.sandy.aster.gateway.dao.mail.MailState;
import com.sandy.aster.gateway.dao.mail.SenderKind;

import java.time.Instant;

/** @param sentAt Null until it is sent, like the recipient */
public record MailVO( long id, SenderKind senderKind, String sender, String subject, String recipient, long sizeBytes,
                      int attachments, MailState state, int attempts, Instant nextAttemptAt, String lastError,
                      Long resendOf, Instant createdAt, Instant sentAt ) {

    public MailVO( Mail m ) {
        this( m.getId(), m.getSenderKind(), m.getSender(), m.getSubject(), m.getRecipient(), m.getSizeBytes(),
              m.getAttachments(), m.getState(), m.getAttempts(), m.getNextAttemptAt(), m.getLastError(),
              m.getResendOf(), m.getCreatedAt(), m.getSentAt() ) ;
    }
}
