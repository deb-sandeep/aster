package com.sandy.aster.homebackup.service.screenshot;

import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.homebackup.service.overview.BackupKind;
import com.sandy.aster.homebackup.service.overview.KindStatus;
import com.sandy.aster.homebackup.service.overview.KindStatus.State;
import com.sandy.aster.homebackup.service.result.ResultService;
import com.sandy.aster.homebackup.service.screenshot.ScreenshotArchive.Month;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * What the pages show about the screenshots. It gives plain lists of times, and
 * leaves it to the pages how to arrange them.
 */
@Service
@RequiredArgsConstructor
public class ScreenshotService implements BackupKind {

    public record MonthInfo( String month, int count, long bytes ) {}

    /**
     * @param newest  In the time of the machine that made it. Null if there is none
     * @param waiting Images that were fetched but not filed
     * @param months  Newest first
     */
    public record Summary( boolean configured, int count, long bytes, LocalDateTime newest,
                           int waiting, List<MonthInfo> months ) {}

    private final ScreenshotProperties props ;
    private final ScreenshotSettings settings ;
    private final ScreenshotArchive archive ;
    private final ResultService results ;

    public Summary getSummary() {
        try {
            List<MonthInfo> months = archive.getMonths().stream()
                    .map( m -> new MonthInfo( m.month(), m.count(), m.bytes() ) ).toList() ;
            return new Summary( props.isConfigured(),
                                months.stream().mapToInt( MonthInfo::count ).sum(),
                                months.stream().mapToLong( MonthInfo::bytes ).sum(),
                                archive.newest().orElse( null ), archive.countWaiting(), months ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }

    public Month getMonth( String month ) {
        try {
            return archive.getMonth( month ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }

    /**
     * @param date Like 2026-01-31
     * @param time Like 142500
     */
    public Path getImage( String date, String time ) {
        // Only names in the exact form get through, so no path can lead elsewhere
        Optional<Path> file = props.isConfigured()
                ? ScreenshotName.parse( date + " " + time + ".png" ).map( archive::fileOf ).filter( Files::isRegularFile )
                : Optional.empty() ;
        return file.orElseThrow( () -> new NotFoundException( "There is no such screenshot" ) ) ;
    }

    @Override public String id() { return ScreenshotPull.KIND ; }
    @Override public String displayName() { return "Screenshots" ; }
    @Override public String jobName() { return "screenshots" ; }

    /** By the newest image, whoever fetched it: a source that stopped is noticed too. */
    @Override
    public KindStatus status() {
        if( !props.isConfigured() ) return KindStatus.notConfigured() ;

        Summary summary = getSummary() ;
        if( summary.newest() == null ) {
            return new KindStatus( State.NEVER, "There are no screenshots", null, 0L ) ;
        }
        Instant newest = summary.newest().atZone( ZoneId.systemDefault() ).toInstant() ;
        Duration age = new QuietHours( props.quietFrom(), props.quietTo() )
                .activeTime( summary.newest(), LocalDateTime.now() ) ;
        if( age.compareTo( Duration.ofHours( settings.getMaxAgeHours() ) ) > 0 ) {
            return new KindStatus( State.STALE, "No new screenshot for more than " + settings.getMaxAgeHours() + " hours",
                                   newest, summary.bytes() ) ;
        }
        if( results.last( id(), ScreenshotPull.ITEM ).filter( r -> !r.isSuccess() ).isPresent() ) {
            return new KindStatus( State.FAILED, "The last run failed", newest, summary.bytes() ) ;
        }
        return new KindStatus( State.OK, String.format( "%,d screenshots", summary.count() ), newest, summary.bytes() ) ;
    }
}
