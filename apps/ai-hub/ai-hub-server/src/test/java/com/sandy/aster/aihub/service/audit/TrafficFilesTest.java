package com.sandy.aster.aihub.service.audit;

import com.sandy.aster.core.AsterProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrafficFilesTest {

    @TempDir Path home ;

    @Test
    void keepsAndDeletesTheFilesOfAJob() throws Exception {
        TrafficFiles files = new TrafficFiles( new AsterProperties( "ai-hub", home, null ) ) ;
        String path = files.pathFor( "My app/../x", 7, Instant.now() ) ;
        String longer = files.pathFor( "My app/../x", 77, Instant.now() ) ;
        assertThat( path ).matches( "\\d{4}-\\d\\d/\\d\\d/My_app_.._x/\\d{6}-\\d{3}-j7" ) ;
        assertThat( files.write( path, "a1.sent", "{\"ü\":1}" ) ).isEqualTo( 8 ) ;
        files.write( longer, "request", "{}" ) ;
        assertThat( files.read( path, "a1.sent" ) ).isEqualTo( "{\"ü\":1}" ) ;
        assertThat( files.usedBytes() ).isEqualTo( 10 ) ;
        files.delete( path, 1 ) ;
        files.deleteEmptyFolders( path ) ;
        assertThat( files.exists( path, "a1.sent" ) ).isFalse() ;
        assertThat( files.exists( longer, "request" ) ).isTrue() ;
    }

    @Test
    void keepsAnImageOnce() throws Exception {
        TrafficFiles files = new TrafficFiles( new AsterProperties( "ai-hub", home, null ) ) ;
        byte[] image = { 1, 2, 3 } ;
        String hash = TrafficFiles.hash( image ) ;
        assertThat( files.writeImage( hash, image ) ).isEqualTo( 3 ) ;
        assertThat( files.writeImage( hash, image ) ).isZero() ;
        assertThat( files.readImage( hash ) ).isEqualTo( image ) ;
    }

    @Test
    void staysInItsFolder() throws Exception {
        TrafficFiles files = new TrafficFiles( new AsterProperties( "ai-hub", home, null ) ) ;
        Files.writeString( home.resolve( "secret.x.json" ), "no" ) ;
        assertThatThrownBy( () -> files.read( "../../../secret", "x" ) ).isInstanceOf( IllegalArgumentException.class ) ;
        assertThatThrownBy( () -> files.readImage( "../x" ) ).isInstanceOf( IllegalArgumentException.class ) ;
    }

    @Test
    void removesWhatIsEmpty() throws Exception {
        TrafficFiles files = new TrafficFiles( new AsterProperties( "ai-hub", home, null ) ) ;
        files.write( "2027-01/01/app/x-j1", "request", "{}" ) ;
        files.delete( "2027-01/01/app/x-j1", 0 ) ;
        files.deleteEmptyFolders( "2027-01/01/app/x-j1" ) ;
        assertThat( home.resolve( "data/ai-hub/traffic" ) ).isEmptyDirectory() ;
    }
}
