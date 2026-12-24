package com.sandy.aster.gateway.dao.user;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A role that a user holds in one application. */
@Data
@NoArgsConstructor
@Entity
@Table( name = "app_user_role" )
public class UserRole {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private Long userId ;
    private String appId ;
    private String role ;

    public UserRole( Long userId, String appId, String role ) {
        this.userId = userId ;
        this.appId = appId ;
        this.role = role ;
    }
}
