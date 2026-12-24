package com.sandy.dbtestapp;

import com.sandy.aster.core.nvpconfig.NVPCfg;
import com.sandy.aster.core.nvpconfig.NVPConfig;
import com.sandy.aster.core.nvpconfig.NVPConfigChangeListener;
import com.sandy.aster.core.nvpconfig.NVPConfigGroup;
import lombok.Getter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Transactional, so that Spring wraps it in a proxy. */
@Getter
@Component
@Transactional
@NVPConfigGroup( groupName = "Notes" )
public class NoteSettings {

    @NVPConfig( description = "Most open notes allowed" )
    private int maxOpen = 5 ;

    @NVPConfig( configName = "colours" )
    private List<String> colours = List.of( "red", "blue" ) ;

    @NVPConfig
    private LocalDate since = LocalDate.of( 2026, 1, 31 ) ;

    @NVPConfig( updateOnChange = false )
    private boolean fixed = true ;

    private final List<NVPCfg> changes = new ArrayList<>() ;

    @NVPConfigChangeListener
    void changed( NVPCfg cfg ) {
        changes.add( cfg ) ;
    }
}
