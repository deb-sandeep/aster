package com.sandy.aster.aihub.service.audit;

import com.sandy.aster.aihub.dao.StorageDao;
import com.sandy.aster.aihub.dao.StorageDao.Sample;
import com.sandy.aster.aihub.dao.StorageDao.Size;
import com.sandy.aster.aihub.service.HubSettings;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** How much space the audit takes, and how long it will last. */
@Service
@RequiredArgsConstructor
public class StorageService {

    private static final int DAYS = 30 ;

    /** @param daysLeft Until sending stops. Null if space doesn't shrink, or after too few days to tell */
    public record Forecast( long usedBytes, long freeBytes, long stopAtBytes, Long growthPerDay, Long daysLeft ) {}

    public record Overview( Forecast forecast, List<Size> byKind, List<Size> byApp, List<Size> byMonth, List<Sample> samples,
                            Pruner.Progress pruning, String stopped ) {}

    private final StorageDao dao ;
    private final TrafficFiles files ;
    private final HubSettings settings ;
    private final Pruner pruner ;
    private final AuditGuard guard ;
    private final Clock clock ;

    public Overview overview() throws IOException {
        List<Sample> samples = dao.samplesSince( LocalDate.now( clock ).minusDays( DAYS ) ) ;
        return new Overview( forecast(), List.of( dao.images(), dao.replies(), dao.requests() ), dao.byApp(), dao.byMonth(), samples,
                             pruner.progress(), guard.problem() ) ;
    }

    /** Takes the faster of the audit's own growth and the loss of space on the disk, which other programs use too. */
    public Forecast forecast() throws IOException {
        long used = used() ;
        long free = files.freeBytes() ;
        long stop = settings.getStopAtFreeGb() * AuditGuard.GB ;
        List<Sample> samples = dao.samplesSince( LocalDate.now( clock ).minusDays( DAYS ) ) ;
        if( samples.isEmpty() ) return new Forecast( used, free, stop, null, null ) ;
        Sample first = samples.getFirst() ;
        long days = ChronoUnit.DAYS.between( first.day(), LocalDate.now( clock ) ) ;
        if( days < 3 ) return new Forecast( used, free, stop, null, null ) ;
        long growth = ( used - first.used() ) / days ;
        long loss = Math.max( growth, ( first.free() - free ) / days ) ;
        return new Forecast( used, free, stop, growth, loss <= 0 ? null : Math.max( 0, free - stop ) / loss ) ;
    }

    public void sample() throws IOException { dao.saveSample( LocalDate.now( clock ), used(), files.freeBytes() ) ; }

    /** @return Bytes on the disk less those in the database. Much of a difference means that files are missing, or don't belong there */
    public long difference() throws IOException { return files.usedBytes() - used() ; }

    private long used() { return dao.requests().bytes() + dao.replies().bytes() + dao.images().bytes() ; }
}
