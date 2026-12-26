package com.sandy.aster.gateway.dao.mail;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;

/** Lets another system at home send mails. Only the hash of the key is kept. */
@Data
@Entity
@Table( name = "mail_key" )
public class MailKey {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String name ;
    private String keyHash ;
    private Instant createdAt ;
    private Instant lastUsedAt ;
    private Instant revokedAt ;
}
