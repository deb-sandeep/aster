package com.sandy.aster.core.clientdata.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table( name = "core_client_data" )
public class ClientData {

    /** The owner of shared entries. Real user IDs start at 1. */
    public static final long SHARED = 0 ;

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Integer id ;

    private long ownerId ;
    private String clusterName ;
    private String dataKey ;

    // JSON text, checked before it is saved
    @Column( columnDefinition = "LONGTEXT" )
    private String dataValue ;

    private Instant createdAt ;
    private Instant updatedAt ;
}
