package com.sandy.aster.homebackup.service.screenshot;

import com.sandy.aster.homebackup.service.command.CommandRunner;
import com.sandy.aster.homebackup.service.command.ProgramPaths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** With a stand-in for SSH that runs the commands on this machine, and the real rsync. */
class SshScreenshotSourceTest {

    @TempDir Path home ;

    @Test
    void listsCopiesAndDeletes() throws Exception {
        Path remote = Files.createDirectories( home.resolve( "shots" ) ) ;
        Path old = Files.writeString( remote.resolve( "2026-01-31 235500.png" ), "one" ) ;
        Path other = Files.writeString( remote.resolve( "it's; $(odd).png" ), "two" ) ;
        Files.writeString( remote.resolve( "2026-02-01 000000.png" ), "still being written" ) ;
        Files.writeString( remote.resolve( "notes.txt" ), "text" ) ;
        for( Path file : List.of( old, other ) ) {
            Files.setLastModifiedTime( file, FileTime.from( Instant.now().minusSeconds( 600 ) ) ) ;
        }
        Path ssh = home.resolve( "ssh" ) ;
        Files.writeString( ssh, """
                #!/bin/sh
                # Leaves out the options and the host, and runs the rest
                while [ "$1" = -o ]; do shift 2 ; done
                shift
                cd '%s' && exec sh -c "$*"
                """.formatted( home ) ) ;
        ssh.toFile().setExecutable( true ) ;

        var props = new ScreenshotProperties( home.resolve( "archive" ), "host", "shots", true, null, null ) ;
        var source = new SshScreenshotSource( new CommandRunner(),
                new ProgramPaths( "", "", "", "/usr/bin/rsync", ssh.toString() ), props ) ;

        assertThat( source.list( 2 ) )
                .containsOnlyKeys( "2026-01-31 235500.png", "it's; $(odd).png" )
                .containsEntry( "2026-01-31 235500.png", Checksum.sha256( old ) ) ;

        Path staging = Files.createDirectories( home.resolve( "archive/incoming" ) ) ;
        source.copy( List.of( "2026-01-31 235500.png" ), staging ) ;
        assertThat( staging.resolve( "2026-01-31 235500.png" ) ).hasContent( "one" ) ;

        source.delete( List.of( "2026-01-31 235500.png" ) ) ;
        assertThat( old ).doesNotExist() ;
        assertThat( remote.toFile().list() ).hasSize( 3 ) ;

        source.delete( List.of( "it's; $(odd).png" ) ) ;
        assertThat( other ).doesNotExist() ;
    }
}
