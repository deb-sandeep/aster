package com.sandy.aster.aihub.service;

import com.sandy.aster.core.nvpconfig.NVPConfig;
import com.sandy.aster.core.nvpconfig.NVPConfigGroup;
import lombok.Getter;
import org.springframework.stereotype.Component;

/** What can be changed while the hub runs. */
@Getter
@Component
@NVPConfigGroup( groupName = "Hub" )
public class HubSettings {

    @NVPConfig( description = "Sending stops when less than this is free, in GB" )
    private int stopAtFreeGb = 10 ;

    @NVPConfig( description = "Warn when less than this is free, in GB" )
    private int warnAtFreeGb = 50 ;

    @NVPConfig( description = "Warn when space lasts for fewer days than this" )
    private int warnAtDays = 30 ;

    @NVPConfig( description = "Report an error when space lasts for fewer days than this" )
    private int errorAtDays = 7 ;

    @NVPConfig( description = "Hours before midnight UTC from which a job for 'today' may use paid models" )
    private int payHoursBeforeMidnight = 2 ;

    @NVPConfig( description = "Warn when a job for 'now' has waited for this many minutes" )
    private int warnAtWaitingMinutes = 10 ;

    @NVPConfig( description = "Paid model whose price is used to estimate what was saved" )
    private String compareWith = "" ;
}
