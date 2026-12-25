package com.sandy.aster.homebackup.service.command;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CommandRunnerTest {

    private final CommandRunner runner = new CommandRunner() ;

    @Test
    void givesOutputAndPassesInput() throws Exception {
        assertThat( runner.run( Command.of( "/bin/cat" ), "text" ) ).isEqualTo( "text" ) ;
        assertThat( runner.run( Command.of( "/bin/sh", "-c", "echo $X" ).withEnv( Map.of( "X", "1" ) ) ) )
                .isEqualTo( "1\n" ) ;
    }

    @Test
    void failsWithWhatTheProgramSaid() {
        assertThatThrownBy( () -> runner.run( Command.of( "/bin/sh", "-c", "echo no such host >&2; exit 3" ) ) )
                .hasMessage( "sh ended with code 3: no such host" ) ;
    }

    @Test
    void endsAProgramThatTakesTooLong() {
        long start = System.nanoTime() ;
        assertThatThrownBy( () -> runner.run( Command.of( "/bin/sleep", "20" ).within( Duration.ofMillis( 200 ) ) ) )
                .hasMessageContaining( "was ended after" ) ;
        assertThat( Duration.ofNanos( System.nanoTime() - start ) ).isLessThan( Duration.ofSeconds( 5 ) ) ;
    }

    @Test
    void stoppingTheServerEndsRunningPrograms() throws Exception {
        Thread stopper = Thread.startVirtualThread( () -> {
            try { Thread.sleep( 300 ) ; } catch( InterruptedException ignored ) {}
            runner.stopAll() ;
        } ) ;
        assertThatThrownBy( () -> runner.run( Command.of( "/bin/sleep", "20" ) ) ).hasMessageContaining( "sleep ended" ) ;
        stopper.join() ;
    }

    @Test
    void pipesThroughAFilterAndKeepsEveryByte() throws Exception {
        // 0xE9 alone isn't valid UTF-8
        runner.pipe( Command.of( "/usr/bin/printf", "drop\\nkeep \\351\\n" ), "first\n",
                     line -> line.equals( "drop" ) ? null : line,
                     Command.of( "/bin/sh", "-c", "test \"$(od -An -tx1 | tr -d ' \\n')\" = 66697273740a6b65657020e90a" ) ) ;
    }

    @Test
    void aPipeFailsWithItsTarget() {
        assertThatThrownBy( () -> runner.pipe( Command.of( "/bin/echo", "x" ), "", line -> line,
                                               Command.of( "/bin/sh", "-c", "cat >/dev/null; echo bad SQL >&2; exit 1" ) ) )
                .hasMessage( "sh ended with code 1: bad SQL" ) ;
    }
}
