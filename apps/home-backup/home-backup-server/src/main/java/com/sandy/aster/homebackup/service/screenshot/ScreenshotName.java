package com.sandy.aster.homebackup.service.screenshot;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Optional;

/** The only place that knows how the files are named: "2026-01-31 142500.png". */
public record ScreenshotName( LocalDateTime takenAt ) {

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern( "uuuu-MM-dd HHmmss'.png'" )
                             .withResolverStyle( ResolverStyle.STRICT ) ;

    /** @return Empty if the file isn't a screenshot */
    public static Optional<ScreenshotName> parse( String fileName ) {
        try {
            return Optional.of( new ScreenshotName( LocalDateTime.parse( fileName, FORMAT ) ) ) ;
        }
        catch( DateTimeException e ) {
            return Optional.empty() ;
        }
    }

    public String fileName() {
        return FORMAT.format( takenAt ) ;
    }

    /** "2026-01", also the name of the folder. */
    public String month() {
        return fileName().substring( 0, 7 ) ;
    }

    public String date() {
        return fileName().substring( 0, 10 ) ;
    }

    /** "142500" */
    public String time() {
        return fileName().substring( 11, 17 ) ;
    }
}
