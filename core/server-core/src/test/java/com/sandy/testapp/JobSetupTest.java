package com.sandy.testapp;

import com.sandy.aster.core.job.JobManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobSetupTest {

    @TempDir Path home ;
    private TestDb db ;

    @BeforeEach
    void createSchema() throws Exception {
        db = TestDb.fresh( "aster_job_setup_test" ) ;
    }

    @AfterEach
    void dropSchema() throws Exception {
        db.drop() ;
    }

    @Test
    void mistakesInTheSetupStopTheServer() {
        assertThatThrownBy( () -> start( "--aster.jobs.x.type=NoSuchJob" ) )
                .hasMessageContaining( "'NoSuchJob'" ) ;
        assertThatThrownBy( () -> start( "--aster.jobs.x.type=CounterJob", "--aster.jobs.x.schedule=0 0 25 * * ?" ) )
                .hasMessageContaining( "invalid schedule" ) ;
    }

    @Test
    void aRunCutOffByARestartIsFailed() throws Exception {
        start().close() ;
        db.execute( "INSERT INTO core_job_run ( job_name, trigger_type, started_at, result, request_id ) " +
                    "VALUES ( 'x', 'SCHEDULE', UTC_TIMESTAMP(), 'RUNNING', 'r' )" ) ;
        Path folder = Files.createDirectories( home.resolve( "status/setup-test" ) ) ;
        Path gone = Files.writeString( folder.resolve( "gone.json" ), "{}" ) ;

        start( "--aster.jobs.x.type=CounterJob" ).close() ;
        assertThat( db.value( "SELECT CONCAT( result, ': ', remarks ) FROM core_job_run" ) )
                .isEqualTo( "FAILURE: Interrupted by a restart" ) ;
        assertThat( Files.readString( folder.resolve( "x.json" ) ) ).contains( "\"failed\"" ) ;
        assertThat( gone ).doesNotExist() ;
    }

    @Test
    void stoppingWaitsForAJob() throws Exception {
        CounterJob.gate = new CountDownLatch( 1 ) ;
        var ctx = start( SLOW ) ;
        ctx.getBean( JobManager.class ).runNow( "x", "user1" ) ;
        awaitStart() ;
        CompletableFuture<Void> closing = CompletableFuture.runAsync( ctx::close ) ;
        Thread.sleep( 700 ) ;
        assertThat( closing ).isNotDone() ;
        CounterJob.gate.countDown() ;
        closing.get( 10, TimeUnit.SECONDS ) ;
        assertThat( db.value( "SELECT CONCAT( result, ': ', remarks ) FROM core_job_run" ) ).startsWith( "SUCCESS: Run 1" ) ;
        assertThat( Files.readString( home.resolve( "status/setup-test/x.json" ) ) ).contains( "\"ok\"" ) ;
    }

    @Test
    void aJobThatTakesTooLongIsCutOff() throws Exception {
        CounterJob.gate = new CountDownLatch( 1 ) ;
        try {
            var ctx = start( SLOW[ 0 ], SLOW[ 1 ], "--aster.job-stop-seconds=1" ) ;
            ctx.getBean( JobManager.class ).runNow( "x", "user1" ) ;
            awaitStart() ;
            ctx.close() ;
            assertThat( db.value( "SELECT CONCAT( result, ': ', remarks ) FROM core_job_run" ) )
                    .isEqualTo( "FAILURE: Cut off: the server stopped before the job had ended" ) ;
            assertThat( Files.readString( home.resolve( "status/setup-test/x.json" ) ) ).contains( "\"failed\"" ) ;
        }
        finally {
            CounterJob.gate.countDown() ;
        }
    }

    private static final String[] SLOW = { "--aster.jobs.x.type=CounterJob", "--aster.jobs.x.data.end=wait" } ;

    // The status file says so before the job itself begins
    private void awaitStart() throws Exception {
        Thread.sleep( 300 ) ;
        assertThat( Files.readString( home.resolve( "status/setup-test/x.json" ) ) ).contains( "\"running\"" ) ;
    }

    /** The packaged file defines the job, and the external folder changes one setting. */
    @Test
    void externalConfigurationOverridesOneSetting() throws Exception {
        Path config = Files.createDirectory( home.resolve( "config" ) ) ;
        Files.writeString( config.resolve( "application.properties" ),
                           "aster.jobs.packaged.schedule=0 0 4 * * ?" ) ;
        try( var ctx = start( "--spring.config.location=classpath:jobtest/,file:" + config + "/" ) ) {
            var job = ctx.getBean( JobManager.class ).getJobs().getFirst() ;
            assertThat( job.name() ).isEqualTo( "packaged" ) ;
            assertThat( job.schedule() ).isEqualTo( "0 0 4 * * ?" ) ;
            assertThat( job.description() ).isEqualTo( "From the jar" ) ;
        }
    }

    private ConfigurableApplicationContext start( String... args ) {
        return new SpringApplicationBuilder( TestApp.class )
                .web( WebApplicationType.NONE )
                .properties( "aster.app-id=setup-test",
                             "aster.home=" + home,
                             "spring.datasource.url=" + db.url(),
                             "spring.datasource.username=" + db.username(),
                             "spring.datasource.password=" + db.password() )
                .run( args ) ;
    }
}
