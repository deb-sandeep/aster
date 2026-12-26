package com.sandy.aster.gateway.dao.mail;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.ToString;

import java.time.Instant;

@Data
@Entity
@Table( name = "mail_setting" )
public class MailSetting {

    public static final long ONLY_ID = 1 ;

    @Id
    private Long id ;

    private boolean enabled ;
    private String host ;
    private int port ;
    @Enumerated( EnumType.STRING )
    private MailSecurity security ;
    private String username ;
    // Null if there is none
    @ToString.Exclude
    private String passwordEncrypted ;
    // Null to use the login
    private String fromAddress ;
    private String fromName ;
    private String recipient ;
    // How a browser reaches the gateway, for links. Null for none
    private String publicUrl ;
    private boolean alertsEnabled ;
    // 0 for ever
    private int keepDays ;
    private Instant updatedAt ;
}
