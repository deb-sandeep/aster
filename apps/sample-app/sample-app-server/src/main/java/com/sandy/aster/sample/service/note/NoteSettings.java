package com.sandy.aster.sample.service.note;

import com.sandy.aster.core.nvpconfig.NVPConfig;
import com.sandy.aster.core.nvpconfig.NVPConfigGroup;
import lombok.Getter;
import org.springframework.stereotype.Component;

@Getter
@Component
@NVPConfigGroup( groupName = "Notes" )
public class NoteSettings {

    @NVPConfig( description = "Most notes that can be open at a time" )
    private int maxOpenNotes = 50 ;

    @NVPConfig( description = "Days to keep a finished note" )
    private int keepDoneDays = 30 ;
}
