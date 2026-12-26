package com.sandy.aster.homebackup.service.screenshot;

import com.sandy.aster.homebackup.dao.result.BackupResult;
import com.sandy.aster.homebackup.dao.result.repo.BackupResultRepo;
import com.sandy.aster.homebackup.service.result.ResultService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Above all: nothing is deleted at the source that isn't safely filed. */
class ScreenshotPullTest {

    private static final String FIRST = "2026-01-31 235500.png" ;
    private static final String SECOND = "2026-02-01 000000.png" ;

    /** A folder that can be made to misbehave. */
    private static class FakeSource implements ScreenshotSource {
        final Map<String, String> files = new TreeMap<>() ;
        String damaged, missing ;
        boolean unreachable, breaksOff ;

        @Override public Map<String, String> list( int minAgeMinutes ) throws IOException {
            if( unreachable ) throw new IOException( "ssh ended with code 255" ) ;
            Map<String, String> list = new TreeMap<>() ;
            for( var file : files.entrySet() ) list.put( file.getKey(), sha256( file.getValue() ) ) ;
            return list ;
        }

        @Override public void copy( List<String> names, Path folder ) throws IOException {
            for( String name : names ) {
                if( name.equals( missing ) ) continue ;
                Files.writeString( folder.resolve( name ), files.get( name ) + ( name.equals( damaged ) ? "?" : "" ) ) ;
                if( breaksOff ) throw new IOException( "rsync ended with code 30" ) ;
            }
        }

        @Override public void delete( List<String> names ) {
            names.forEach( files::remove ) ;
        }
    }

    @TempDir Path archive ;
    private final FakeSource source = new FakeSource() ;
    private final List<BackupResult> saved = new ArrayList<>() ;

    @BeforeEach
    void twoImages() {
        source.files.put( FIRST, "one" ) ;
        source.files.put( SECOND, "two" ) ;
    }

    @Test
    void filesImagesByMonthAndThenDeletesThem() throws Exception {
        assertThat( pull( true ).pull() ).isEqualTo( 2 ) ;
        assertThat( archive.resolve( "2026-01" ).resolve( FIRST ) ).hasContent( "one" ) ;
        assertThat( archive.resolve( "2026-02" ).resolve( SECOND ) ).hasContent( "two" ) ;
        assertThat( source.files ).isEmpty() ;
        assertThat( saved ).singleElement().satisfies( r -> {
            assertThat( r.isSuccess() ).isTrue() ;
            assertThat( r.getFiles() ).isEqualTo( 2 ) ;
            assertThat( r.getBytes() ).isEqualTo( 6 ) ;
        } ) ;
    }

    @Test
    void deletesNothingUnlessToldTo() throws Exception {
        assertThat( pull( false ).pull() ).isEqualTo( 2 ) ;
        assertThat( source.files ).hasSize( 2 ) ;
        assertThat( pull( false ).pull() ).isZero() ;
        assertThat( saved ).hasSize( 1 ) ;
    }

    @Test
    void keepsADamagedImageAtTheSource() {
        source.damaged = FIRST ;
        assertThatThrownBy( () -> pull( true ).pull() ).hasMessageContaining( "differs from the original" ) ;
        assertThat( source.files ).containsOnlyKeys( FIRST ) ;
        assertThat( archive.resolve( "2026-01" ).resolve( FIRST ) ).doesNotExist() ;
        assertThat( archive.resolve( "2026-02" ).resolve( SECOND ) ).exists() ;
        assertThat( saved ).singleElement().satisfies( r -> assertThat( r.isSuccess() ).isFalse() ) ;

        // The next copy replaces what is left of it
        source.damaged = null ;
        assertThat( catchAny( () -> pull( true ).pull() ) ).isNull() ;
        assertThat( source.files ).isEmpty() ;
    }

    @Test
    void keepsAnImageThatDidNotArrive() {
        source.missing = SECOND ;
        assertThatThrownBy( () -> pull( true ).pull() ).hasMessageContaining( "didn't arrive" ) ;
        assertThat( source.files ).containsOnlyKeys( SECOND ) ;
    }

    @Test
    void filesWhatArrivedBeforeTheCopyBrokeOff() {
        source.breaksOff = true ;
        assertThatThrownBy( () -> pull( true ).pull() ).hasMessageContaining( "code 30" ) ;
        assertThat( source.files ).containsOnlyKeys( SECOND ) ;
        assertThat( archive.resolve( "2026-01" ).resolve( FIRST ) ).hasContent( "one" ) ;
    }

    @Test
    void neverReplacesADifferentImage() throws Exception {
        Path existing = Files.createDirectories( archive.resolve( "2026-01" ) ).resolve( FIRST ) ;
        Files.writeString( existing, "another" ) ;
        assertThatThrownBy( () -> pull( true ).pull() ).hasMessageContaining( "A different" ) ;
        assertThat( existing ).hasContent( "another" ) ;
        assertThat( source.files ).containsOnlyKeys( FIRST ) ;
        assertThat( archive.resolve( "incoming" ).resolve( FIRST ) ).hasContent( "one" ) ;
    }

    @Test
    void acceptsAnImageThatWasFiledBeforeButNotDeleted() throws Exception {
        Files.writeString( Files.createDirectories( archive.resolve( "2026-01" ) ).resolve( FIRST ), "one" ) ;
        assertThat( pull( true ).pull() ).isEqualTo( 2 ) ;
        assertThat( source.files ).isEmpty() ;
        assertThat( archive.resolve( "incoming" ) ).isEmptyDirectory() ;
    }

    @Test
    void leavesFilesWithOtherNamesAlone() {
        source.files.put( "2026-02-30 000000.png", "no such day" ) ;
        source.files.put( "chart.png", "not a screenshot" ) ;
        assertThatThrownBy( () -> pull( true ).pull() ).hasMessageContaining( "chart.png" ) ;
        assertThat( source.files ).containsOnlyKeys( "2026-02-30 000000.png", "chart.png" ) ;
    }

    @Test
    void failsIfTheSourceCannotBeReached() {
        source.unreachable = true ;
        assertThatThrownBy( () -> pull( true ).pull() ).hasMessageContaining( "code 255" ) ;
        assertThat( saved ).hasSize( 1 ) ;
    }

    // ---------------- Helpers ------------------------------------------------

    private ScreenshotPull pull( boolean delete ) {
        var props = new ScreenshotProperties( archive, "host", "folder", delete, null, null ) ;
        BackupResultRepo repo = mock() ;
        when( repo.save( any() ) ).thenAnswer( call -> {
            saved.add( call.getArgument( 0 ) ) ;
            return call.getArgument( 0 ) ;
        } ) ;
        return new ScreenshotPull( props, new ScreenshotSettings(), source, new ScreenshotArchive( props ),
                                   new ResultService( repo ) ) ;
    }

    private static Throwable catchAny( org.assertj.core.api.ThrowableAssert.ThrowingCallable call ) {
        return org.assertj.core.api.Assertions.catchThrowable( call ) ;
    }

    private static String sha256( String text ) throws IOException {
        Path file = Files.createTempFile( "shot", null ) ;
        try {
            return Checksum.sha256( Files.writeString( file, text ) ) ;
        }
        finally {
            Files.delete( file ) ;
        }
    }
}
