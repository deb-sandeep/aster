package com.sandy.aster.homebackup.service.overview;

import com.sandy.aster.core.job.JobInfo;
import com.sandy.aster.core.job.JobManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OverviewService {

    /** @param nextRun Null if the job isn't active */
    public record KindOverview( String id, String name, KindStatus status, Instant nextRun ) {}

    private final List<BackupKind> kinds ;
    private final JobManager jobManager ;

    public List<KindOverview> getOverview() {
        Map<String, JobInfo> jobs = jobManager.getJobs().stream()
                .collect( Collectors.toMap( JobInfo::name, Function.identity() ) ) ;
        return kinds.stream()
                .sorted( Comparator.comparing( BackupKind::displayName ) )
                .map( kind -> {
                    JobInfo job = jobs.get( kind.jobName() ) ;
                    return new KindOverview( kind.id(), kind.displayName(), kind.status(),
                                             job == null ? null : job.nextRun() ) ;
                } )
                .toList() ;
    }
}
