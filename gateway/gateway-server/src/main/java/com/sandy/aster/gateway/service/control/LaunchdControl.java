package com.sandy.aster.gateway.service.control;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asks launchd, which is the only one that remembers what should run. Commands
 * are started directly, never through a shell.
 */
public class LaunchdControl implements AppControl {

    private static final String LAUNCHCTL = "/bin/launchctl" ;
    private static final int COMMAND_SECONDS = 60 ;
    // Longer than ExitTimeOut in the agents, after which launchd kills the process
    private static final int STOP_SECONDS = 45 ;
    private static final int START_ATTEMPTS = 5 ;

    private static final Pattern ID = Pattern.compile( "[a-z0-9][a-z0-9-]*" ) ;
    // One tab: deeper lines belong to parts of the service
    private static final Pattern FIELD = Pattern.compile( "(?m)^\t(pid|runs|last exit code|last terminating signal) = (.*)$" ) ;
    private static final Pattern ELAPSED = Pattern.compile( "(?:(?:(\\d+)-)?(\\d+):)?(\\d+):(\\d+)" ) ;

    private record Result( int code, String output ) {}

    private final Path agents ;
    private final String prefix ;
    private final String domain ;

    /** @param prefix The label of an agent is the prefix and the application's ID */
    public LaunchdControl( Path agents, String prefix ) {
        this.agents = agents ;
        this.prefix = prefix ;
        try {
            this.domain = "gui/" + Files.getAttribute( Path.of( System.getProperty( "user.home" ) ), "unix:uid" ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
    }

    @Override
    public Optional<Process> read( String appId ) {
        String label = label( appId ) ;
        boolean disabled = run( LAUNCHCTL, "print-disabled", domain ).output()
                .contains( "\"" + label + "\" => disabled" ) ;
        Result service = run( LAUNCHCTL, "print", domain + "/" + label ) ;
        if( service.code() != 0 ) {
            return Optional.of( new Process( false, disabled, null, 0, null, null, null ) ) ;
        }

        Integer pid = null ;
        int runs = 0 ;
        String lastExit = null ;
        for( Matcher m = FIELD.matcher( service.output() ) ; m.find() ; ) {
            String value = m.group( 2 ).strip() ;
            switch( m.group( 1 ) ) {
                case "pid"  -> pid = Integer.valueOf( value ) ;
                case "runs" -> runs = Integer.parseInt( value ) ;
                case "last exit code" -> lastExit = value.startsWith( "(" ) ? null : "Exit code " + value ;
                default     -> lastExit = value ;
            }
        }
        return Optional.of( withUsage( new Process( true, disabled, pid, runs, lastExit, null, null ) ) ) ;
    }

    private Process withUsage( Process p ) {
        if( p.pid() == null ) return p ;
        String[] usage = run( "/bin/ps", "-o", "etime=,rss=", "-p", p.pid().toString() ).output().strip().split( "\\s+" ) ;
        Matcher m = ELAPSED.matcher( usage[ 0 ] ) ;
        // It has ended since
        if( usage.length != 2 || !m.matches() ) {
            return new Process( true, p.isDisabled(), null, p.runs(), p.lastExit(), null, null ) ;
        }
        long seconds = ( ( number( m.group( 1 ) ) * 24 + number( m.group( 2 ) ) ) * 60 + number( m.group( 3 ) ) ) * 60 +
                       number( m.group( 4 ) ) ;
        return new Process( true, p.isDisabled(), p.pid(), p.runs(), p.lastExit(), seconds,
                            Integer.parseInt( usage[ 1 ] ) / 1024 ) ;
    }

    private long number( String s ) {
        return s == null ? 0 : Long.parseLong( s ) ;
    }

    @Override
    public void start( String appId ) {
        String target = domain + "/" + label( appId ) ;
        Path agent = agents.resolve( label( appId ) + ".plist" ) ;
        if( !Files.isRegularFile( agent ) ) throw new ControlException( "It has never been deployed here" ) ;

        check( run( LAUNCHCTL, "enable", target ) ) ;
        Result result = null ;
        for( int i = 0; i < START_ATTEMPTS; i++ ) {
            if( isLoaded( target ) ) return ;
            // Right after stopping, launchd sometimes needs another moment
            if( i > 0 ) pause( 1000 ) ;
            result = run( LAUNCHCTL, "bootstrap", domain, agent.toString() ) ;
            if( result.code() == 0 ) return ;
        }
        check( result ) ;
    }

    @Override
    public void stop( String appId ) {
        String target = domain + "/" + label( appId ) ;
        check( run( LAUNCHCTL, "disable", target ) ) ;
        // Fails if it isn't loaded, or if ending takes long. What counts is whether it is gone.
        run( LAUNCHCTL, "bootout", target ) ;
        for( int i = 0; i < STOP_SECONDS * 4; i++ ) {
            if( !isLoaded( target ) ) return ;
            pause( 250 ) ;
        }
        throw new ControlException( "It doesn't stop" ) ;
    }

    @Override
    public void restart( String appId ) {
        String target = domain + "/" + label( appId ) ;
        if( isLoaded( target ) ) check( run( LAUNCHCTL, "kickstart", "-k", target ) ) ;
        else start( appId ) ;
    }

    private boolean isLoaded( String target ) {
        return run( LAUNCHCTL, "print", target ).code() == 0 ;
    }

    // The caller has looked the ID up already. This makes sure that nobody ever forgets.
    private String label( String appId ) {
        if( !ID.matcher( appId ).matches() ) throw new IllegalArgumentException( "Not an application ID: " + appId ) ;
        return prefix + appId ;
    }

    private void check( Result result ) {
        if( result.code() == 0 ) return ;
        throw new ControlException( "launchd refused: " + result.output().strip().lines().findFirst().orElse( "" ) +
                                    " (" + result.code() + ")" ) ;
    }

    private Result run( String... command ) {
        try {
            java.lang.Process p = new ProcessBuilder( command ).redirectErrorStream( true ).start() ;
            p.getOutputStream().close() ;
            String output = new String( p.getInputStream().readAllBytes(), StandardCharsets.UTF_8 ) ;
            if( !p.waitFor( COMMAND_SECONDS, TimeUnit.SECONDS ) ) {
                p.destroyForcibly() ;
                throw new ControlException( "launchd doesn't answer" ) ;
            }
            return new Result( p.exitValue(), output ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( e ) ;
        }
        catch( InterruptedException e ) {
            Thread.currentThread().interrupt() ;
            throw new ControlException( "Interrupted" ) ;
        }
    }

    private void pause( long millis ) {
        try {
            Thread.sleep( millis ) ;
        }
        catch( InterruptedException e ) {
            Thread.currentThread().interrupt() ;
            throw new ControlException( "Interrupted" ) ;
        }
    }
}
