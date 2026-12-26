package com.sandy.aster.gateway.dao.mail;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;

/** A mail that waits, was sent, or failed. Its content is in a file. */
@Data
@Entity
@Table( name = "mail" )
public class Mail {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    @Enumerated( EnumType.STRING )
    private SenderKind senderKind ;
    // ID of an application, or name of a key
    private String sender ;
    // Null if the sender didn't give one
    private String senderMailId ;

    private String subject ;
    // Null until it is sent
    private String recipient ;
    private long sizeBytes ;
    private int attachments ;
    // Year and month, as the name of the folder with its file
    private String folder ;

    @Enumerated( EnumType.STRING )
    private MailState state ;
    private int attempts ;
    private Instant nextAttemptAt ;
    private String lastError ;
    private Long resendOf ;
    private Instant createdAt ;
    private Instant sentAt ;
}
