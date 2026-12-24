package com.sandy.aster.gateway.dao.session;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.Instant;

@Data
@NoArgsConstructor
@Entity
@Table( name = "app_session" )
public class UserSession {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    @ToString.Exclude
    private String tokenHash ;

    private Long userId ;

    // As the browser describes itself
    private String device ;
    private String address ;
    private Instant createdAt ;
    private Instant lastUsedAt ;
}
