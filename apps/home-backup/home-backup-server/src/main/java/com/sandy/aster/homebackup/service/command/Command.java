package com.sandy.aster.homebackup.service.command;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * A program to run, without a shell. Never put a password in the arguments:
 * every user of the machine can see them.
 *
 * @param args   The program and its arguments
 * @param env    Added to the server's environment
 * @param input  File for its standard input, or null
 * @param output File for its standard output, or null
 * @param limit  Ended if it takes longer
 */
public record Command( List<String> args, Map<String, String> env,
                       Path input, Path output, Duration limit ) {

    private static final Duration DEFAULT_LIMIT = Duration.ofMinutes( 30 ) ;

    public static Command of( List<String> args ) {
        return new Command( List.copyOf( args ), Map.of(), null, null, DEFAULT_LIMIT ) ;
    }

    public static Command of( String... args ) {
        return of( List.of( args ) ) ;
    }

    public Command withEnv( Map<String, String> env ) {
        return new Command( args, env, input, output, limit ) ;
    }

    public Command from( Path input ) {
        return new Command( args, env, input, output, limit ) ;
    }

    public Command to( Path output ) {
        return new Command( args, env, input, output, limit ) ;
    }

    public Command within( Duration limit ) {
        return new Command( args, env, input, output, limit ) ;
    }

    /** Name of the program, for messages. */
    public String name() {
        return Path.of( args.getFirst() ).getFileName().toString() ;
    }
}
