package com.sandy.aster.gateway.dao.launchpad;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

/** A tile for something that isn't one of Aster's applications. */
@Data
@Entity
@Table( name = "external_link" )
public class ExternalLink {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String section ;
    // Null for a tile by itself
    private String groupName ;
    private String name ;
    private String icon ;
    private String color ;
    private String url ;

    // As in app.json. The only role is admin.
    private String access ;

    // Null if it isn't checked
    private String healthUrl ;
}
