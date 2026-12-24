package com.sandy.aster.gateway.dao.user;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table( name = "app_user" )
public class User {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String loginName ;
    private String displayName ;

    @ToString.Exclude
    private String passwordHash ;

    @Enumerated( EnumType.STRING )
    private GatewayRole gatewayRole ;

    private boolean enabled ;
    private boolean mustChangePassword ;
    private Instant createdAt ;

    // Null until the first login
    private Instant lastLoginAt ;
}
