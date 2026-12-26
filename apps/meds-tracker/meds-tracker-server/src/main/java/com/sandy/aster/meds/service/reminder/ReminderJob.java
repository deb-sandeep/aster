package com.sandy.aster.meds.service.reminder;

import com.sandy.aster.core.job.AsterJob;
import com.sandy.aster.core.job.JobContext;
import com.sandy.aster.core.job.JobState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ReminderJob extends AsterJob {

    private final ReminderService reminderService ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) {
        List<String> sent = reminderService.sendDue() ;
        return sent.isEmpty() ? "Nothing to send" : "Sent: " + String.join( ", ", sent ) ;
    }
}
