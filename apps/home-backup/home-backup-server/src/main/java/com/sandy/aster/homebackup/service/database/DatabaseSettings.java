package com.sandy.aster.homebackup.service.database;

import com.sandy.aster.core.nvpconfig.NVPConfig;
import com.sandy.aster.core.nvpconfig.NVPConfigGroup;
import lombok.Getter;
import org.springframework.stereotype.Component;

@Getter
@Component
@NVPConfigGroup( groupName = "Databases" )
public class DatabaseSettings {

    @NVPConfig( description = "Daily restore points to keep" )
    private int keepDaily = 14 ;

    @NVPConfig( description = "Weekly restore points to keep" )
    private int keepWeekly = 8 ;

    @NVPConfig( description = "Monthly restore points to keep" )
    private int keepMonthly = 12 ;

    @NVPConfig( description = "Hours after which the last backup is too old" )
    private int maxAgeHours = 26 ;
}
