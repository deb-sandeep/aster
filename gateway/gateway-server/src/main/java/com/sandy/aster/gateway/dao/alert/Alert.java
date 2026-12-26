package com.sandy.aster.gateway.dao.alert;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** One problem, from when it was first reported until it is over. Repeats are counted. */
@Data
@NoArgsConstructor
@Entity
@Table( name = "alert" )
public class Alert {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String appId ;

    // Noticed by the gateway, not reported by the application. Each has its own keys.
    private boolean platform ;
    private String alertKey ;

    @Enumerated( EnumType.STRING )
    private Severity severity ;
    private String title ;
    private String detail ;

    // An address on this server
    private String link ;

    // In the application. Null: only admins see it
    private String role ;

    private Instant raisedAt ;
    private Instant lastAt ;
    private int occurrences ;

    // Null while the problem lasts, or if nobody says when it is over
    private Instant resolvedAt ;
    private Instant mailedAt ;
}
