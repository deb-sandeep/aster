package com.sandy.aster.homebackup.service.screenshot;

import com.sandy.aster.homebackup.service.command.Command;
import com.sandy.aster.homebackup.service.command.CommandRunner;
import com.sandy.aster.homebackup.service.command.ProgramPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** A folder on another machine. SSH must log in there with a key, without asking. */
@Component
@RequiredArgsConstructor
public class SshScreenshotSource implements ScreenshotSource {

    private static final Duration LIMIT = Duration.ofMinutes( 10 ) ;
    private static final int HASH_LENGTH = 64 ;

    private final CommandRunner runner ;
    private final ProgramPaths programs ;
    private final ScreenshotProperties props ;

    @Override
    public Map<String, String> list( int minAgeMinutes ) throws IOException, InterruptedException {
        String output = runner.run( remote( "find . -maxdepth 1 -type f -name '*.png' -mmin +" + minAgeMinutes +
                                            " -exec sha256sum {} +" ) ) ;
        Map<String, String> files = new TreeMap<>() ;
        output.lines().forEach( line -> {
            // "<hash>  ./<name>"
            int name = line.indexOf( "./" ) ;
            if( name > HASH_LENGTH ) files.put( line.substring( name + 2 ), line.substring( 0, HASH_LENGTH ) ) ;
        } ) ;
        return files ;
    }

    @Override
    public void copy( List<String> fileNames, Path folder ) throws IOException, InterruptedException {
        runner.run( Command.of( programs.rsync(), "-t", "--timeout=120", "--files-from=-",
                                "-e", programs.ssh() + " -o BatchMode=yes",
                                props.sshHost() + ":" + props.sourceFolder() + "/", folder + "/" )
                           .within( LIMIT ),
                    String.join( "\n", fileNames ) + "\n" ) ;
    }

    @Override
    public void delete( List<String> fileNames ) throws IOException, InterruptedException {
        runner.run( remote( "xargs -0 rm -f --" ), String.join( "\0", fileNames ) + "\0" ) ;
    }

    // The other side runs this in a shell, so nothing but fixed text goes in. The folder was checked
    private Command remote( String command ) {
        return Command.of( programs.ssh(), "-o", "BatchMode=yes", "-o", "ConnectTimeout=15", props.sshHost(),
                           "cd -- '" + props.sourceFolder() + "' && " + command )
                      .within( LIMIT ) ;
    }
}
