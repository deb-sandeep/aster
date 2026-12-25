package com.sandy.aster.homebackup.service.command;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;

/** Runs other programs, and ends them if they take too long or the server stops. */
@Component
public class CommandRunner {

    private static final int MAX_ERROR_CHARS = 700 ;
    private static final int PIPE_BUFFER = 1 << 20 ;
    private static final Executor THREADS = Thread::startVirtualThread ;

    private final Set<Process> running = ConcurrentHashMap.newKeySet() ;

    private record Started( Command command, Process process, CompletableFuture<String> errors ) {}

    /** @return What the program printed, or nothing if that went to a file */
    public String run( Command command ) throws IOException, InterruptedException {
        return run( command, "" ) ;
    }

    /** @param input Text for the program's standard input */
    public String run( Command command, String input ) throws IOException, InterruptedException {
        Started started = start( command ) ;
        try {
            CompletableFuture<String> output = readAll( started.process().getInputStream() ) ;
            // A program may end without reading everything. Its exit code tells why
            try( var in = started.process().getOutputStream() ) {
                in.write( input.getBytes( StandardCharsets.UTF_8 ) ) ;
            }
            catch( IOException ignored ) {}
            finish( started ) ;
            return output.join() ;
        }
        finally {
            end( started ) ;
        }
    }

    /**
     * Sends the output of one program to another, line by line.
     *
     * @param first  Sent before everything else
     * @param filter Changes a line, or returns null to leave it out. Bytes that
     *               aren't text survive, as each becomes one character.
     */
    public void pipe( Command from, String first, UnaryOperator<String> filter, Command to )
            throws IOException, InterruptedException {

        Started source = start( from ) ;
        Started target = null ;
        try {
            target = start( to ) ;
            CompletableFuture<String> output = readAll( target.process().getInputStream() ) ;
            IOException broken = null ;
            try( var in = new BufferedReader( new InputStreamReader(
                         source.process().getInputStream(), StandardCharsets.ISO_8859_1 ), PIPE_BUFFER ) ;
                 var out = new BufferedWriter( new OutputStreamWriter(
                         target.process().getOutputStream(), StandardCharsets.ISO_8859_1 ), PIPE_BUFFER ) ) {
                out.write( first ) ;
                for( String line; ( line = in.readLine() ) != null; ) {
                    String kept = filter.apply( line ) ;
                    if( kept != null ) {
                        out.write( kept ) ;
                        out.write( '\n' ) ;
                    }
                }
            }
            catch( IOException e ) {
                broken = e ;
            }
            // The target first: if it gave up, the source fails only because of that
            finish( target ) ;
            finish( source ) ;
            if( broken != null ) throw broken ;
            output.join() ;
        }
        finally {
            end( source ) ;
            if( target != null ) end( target ) ;
        }
    }

    @PreDestroy
    void stopAll() {
        running.forEach( Process::destroy ) ;
    }

    private Started start( Command command ) throws IOException {
        ProcessBuilder builder = new ProcessBuilder( command.args() ) ;
        builder.environment().putAll( command.env() ) ;
        if( command.input() != null ) builder.redirectInput( command.input().toFile() ) ;
        if( command.output() != null ) builder.redirectOutput( command.output().toFile() ) ;
        Process process = builder.start() ;
        running.add( process ) ;
        return new Started( command, process, readAll( process.getErrorStream() ) ) ;
    }

    private void finish( Started started ) throws IOException, InterruptedException {
        Command command = started.command() ;
        Duration limit = command.limit() ;
        if( !started.process().waitFor( limit.toMillis(), TimeUnit.MILLISECONDS ) ) {
            throw new CommandFailedException(
                    command.name() + " was ended after " + limit.toSeconds() + " seconds" ) ;
        }
        int code = started.process().exitValue() ;
        if( code != 0 ) {
            throw new CommandFailedException(
                    command.name() + " ended with code " + code + ": " + lastPart( started.errors().join() ) ) ;
        }
    }

    private void end( Started started ) {
        Process process = started.process() ;
        if( process.isAlive() ) {
            process.destroy() ;
            try {
                if( !process.waitFor( 2, TimeUnit.SECONDS ) ) process.destroyForcibly() ;
            }
            catch( InterruptedException e ) {
                process.destroyForcibly() ;
                Thread.currentThread().interrupt() ;
            }
        }
        running.remove( process ) ;
    }

    private static CompletableFuture<String> readAll( InputStream stream ) {
        return CompletableFuture.supplyAsync( () -> {
            try( stream ) {
                return new String( stream.readAllBytes(), StandardCharsets.UTF_8 ) ;
            }
            catch( IOException e ) {
                return "" ;
            }
        }, THREADS ) ;
    }

    private static String lastPart( String text ) {
        String stripped = text.strip() ;
        return stripped.substring( Math.max( 0, stripped.length() - MAX_ERROR_CHARS ) ) ;
    }
}
