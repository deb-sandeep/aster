package com.sandy.aster.homebackup.service.screenshot;

import com.sandy.aster.core.nvpconfig.NVPConfig;
import com.sandy.aster.core.nvpconfig.NVPConfigGroup;
import lombok.Getter;
import org.springframework.stereotype.Component;

@Getter
@Component
@NVPConfigGroup( groupName = "Screenshots" )
public class ScreenshotSettings {

    @NVPConfig( description = "Minutes before an image is fetched, as it could still be being written" )
    private int minAgeMinutes = 2 ;

    @NVPConfig( description = "Hours after which the newest image is too old" )
    private int maxAgeHours = 3 ;
}
