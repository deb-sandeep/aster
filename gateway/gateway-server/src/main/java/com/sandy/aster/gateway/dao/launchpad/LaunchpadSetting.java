package com.sandy.aster.gateway.dao.launchpad;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.Instant;

/** What an admin has decided about one section, group, tile or link. */
@Data
@Entity
@Table( name = "launchpad_setting" )
public class LaunchpadSetting {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Long id ;

    private String itemKey ;
    private boolean hidden ;
    private int sortOrder ;
    // 1 is on the left. Only sections use it.
    private int columnNo = 1 ;

    // When the item was last on the launchpad
    private Instant lastSeenAt ;
}
