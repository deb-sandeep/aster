package com.sandy.aster.gateway.dao.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@Entity
@Table( name = "audit_log" )
public class AuditEntry {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private Instant at ;

    // Who did it. Null for a failed login of an unknown name.
    private Long userId ;
    private String loginName ;

    private String action ;
    private String target ;
    private String result ;
    private String detail ;
}
