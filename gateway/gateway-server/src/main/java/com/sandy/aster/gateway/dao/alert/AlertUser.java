package com.sandy.aster.gateway.dao.alert;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** What one user has done with an alert. There is none before that. */
@Data
@NoArgsConstructor
@Entity
@Table( name = "alert_user" )
public class AlertUser {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private long alertId ;
    private long userId ;

    // Null if unread
    private Instant readAt ;
    private boolean pinned ;
}
