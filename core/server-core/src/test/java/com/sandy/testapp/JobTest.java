package com.sandy.testapp;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import static org.assertj.core.api.Assertions.assertThat;

@TestPropertySource( properties = {
        "aster.jobs.good.type=CounterJob",       "aster.jobs.good.data.end=well",
        "aster.jobs.good.schedule=0 0 2 * * ?",
        "aster.jobs.other.type=CounterJob",      "aster.jobs.other.data.end=well",
        "aster.jobs.slow.type=CounterJob",       "aster.jobs.slow.data.end=wait",
        "aster.jobs.bad.type=CounterJob",        "aster.jobs.bad.data.end=throw",
        "aster.jobs.fatal.type=CounterJob",      "aster.jobs.fatal.data.end=error",
        "aster.jobs.steps.type=CounterJob",      "aster.jobs.steps.data.end=checkpoint",
        "aster.jobs.nodata.type=CounterJob",
        "aster.jobs.end-a.type=CounterJob",      "aster.jobs.end-a.data.end=well",
        "aster.jobs.end-b.type=CounterJob",      "aster.jobs.end-b.data.end=well",
        "aster.jobs.end-c.type=CounterJob",      "aster.jobs.end-c.data.end=well",
        "aster.jobs.end-d.type=CounterJob",      "aster.jobs.end-d.data.end=well",
        "aster.jobs.off.type=CounterJob",        "aster.jobs.off.active=false",
        "aster.jobs.off.schedule=* * * * * ?",
        "aster.jobs.ticking.type=CounterJob",    "aster.jobs.ticking.data.end=well",
        "aster.jobs.ticking.schedule=* * * * * ?" } )
class JobTest extends DbWebTestBase {

    private static TestDb db ;

    @DynamicPropertySource
    static void database( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_job_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
    }

    @AfterAll
    static void dropSchema() throws Exception {
        db.drop() ;
    }

    @Test
    void stateIsKeptPerJobBetweenRuns() throws Exception {
        assertThat( run( "good" ).at( "/remarks" ).asString() ).startsWith( "Run 1" ) ;
        JsonNode second = run( "good" ) ;
        assertThat( second.at( "/remarks" ).asString() ).startsWith( "Run 2" ) ;
        assertThat( second.at( "/triggeredBy" ).asString() ).isEqualTo( "user1" ) ;
        assertThat( run( "other" ).at( "/remarks" ).asString() ).startsWith( "Run 1" ) ;

        JsonNode status = status( "good" ) ;
        assertThat( status.at( "/overall" ).asString() ).isEqualTo( "ok" ) ;
        assertThat( status.at( "/headline" ).asString() ).isEqualTo( "Run 2" ) ;
        assertThat( status.at( "/detail/count" ).asInt() ).isEqualTo( 2 ) ;
        assertThat( Instant.parse( status.at( "/next_scheduled" ).asString() ) ).isAfter( Instant.now() ) ;
    }

    @Test
    void runsOlderThanTheHistoryAreDeleted() throws Exception {
        db.execute( "INSERT INTO core_job_run ( job_name, trigger_type, started_at, result, request_id ) VALUES " +
                    "( 'ancient', 'MANUAL', UTC_TIMESTAMP() - INTERVAL 91 DAY, 'SUCCESS', 'r' ), " +
                    "( 'ancient', 'MANUAL', UTC_TIMESTAMP() - INTERVAL 89 DAY, 'SUCCESS', 'r' )" ) ;
        run( "end-a" ) ;
        Thread.sleep( 200 ) ;
        assertThat( search( "job=ancient" ).at( "/totalRuns" ).asInt() ).isEqualTo( 1 ) ;
    }

    // MariaDB cancels a transaction that touches a row another one has just changed
    @Test
    void jobsThatEndAtTheSameTimeKeepTheirResults() throws Exception {
        List<String> jobs = List.of( "end-a", "end-b", "end-c", "end-d" ) ;
        for( int round = 0; round < 15; round++ ) {
            List<Long> ids = new ArrayList<>() ;
            for( String job : jobs ) ids.add( start( job ).data().asLong() ) ;
            for( long id : ids ) {
                assertThat( await( id ).at( "/result" ).asString() ).isEqualTo( "SUCCESS" ) ;
            }
        }
    }

    @Test
    void failuresAreRecordedAndDropTheirState() throws Exception {
        JsonNode bad = run( "bad" ) ;
        assertThat( bad.at( "/result" ).asString() ).isEqualTo( "FAILURE" ) ;
        assertThat( bad.at( "/remarks" ).asString() ).isEqualTo( "no luck" ) ;
        assertThat( bad.at( "/stackTrace" ).asString() ).contains( "CounterJob" ) ;
        assertThat( status( "bad" ).at( "/overall" ).asString() ).isEqualTo( "failed" ) ;
        run( "bad" ) ;
        assertThat( status( "bad" ).at( "/detail/count" ).asInt() ).isEqualTo( 1 ) ;
        assertThat( run( "nodata" ).at( "/remarks" ).asString() ).isEqualTo( "Job nodata needs data 'end'" ) ;
    }

    @Test
    void anErrorDoesNotBlockTheJob() throws Exception {
        assertThat( run( "fatal" ).at( "/remarks" ).asString() ).isEqualTo( "StackOverflowError" ) ;
        assertThat( run( "fatal" ).at( "/result" ).asString() ).isEqualTo( "FAILURE" ) ;
    }

    @Test
    void aCheckpointSurvivesAFailure() throws Exception {
        run( "steps" ) ;
        run( "steps" ) ;
        assertThat( status( "steps" ).at( "/detail/count" ).asInt() ).isEqualTo( 2 ) ;
    }

    @Test
    void aJobNeverOverlapsItself() throws Exception {
        CounterJob.gate = new CountDownLatch( 1 ) ;
        long id = start( "slow" ).data().asLong() ;
        try {
            Reply second = start( "slow" ) ;
            assertThat( second.status() ).isEqualTo( 409 ) ;
            assertThat( second.message() ).contains( "already running" ) ;
            assertThat( status( "slow" ).at( "/overall" ).asString() ).isEqualTo( "running" ) ;
        }
        finally {
            CounterJob.gate.countDown() ;
        }
        assertThat( await( id ).at( "/result" ).asString() ).isEqualTo( "SUCCESS" ) ;
        assertThat( start( "slow" ).status() ).isEqualTo( 200 ) ;
    }

    @Test
    void onlyKnownActiveJobsRunAndOnlyForUsers() throws Exception {
        assertThat( start( "nope" ).status() ).isEqualTo( 404 ) ;
        assertThat( start( "off" ).status() ).isEqualTo( 409 ) ;
        assertThat( call( GUEST, "POST", "/Job/good/Run", null ).status() ).isEqualTo( 401 ) ;
        assertThat( call( GUEST, "GET", "/Job", null ).status() ).isEqualTo( 401 ) ;
        assertThat( call( GUEST, "DELETE", "/Job/Run", null ).status() ).isEqualTo( 401 ) ;
        assertThat( call( "1", "GET", "/Job", null ).data().size() ).isEqualTo( 13 ) ;
    }

    @Test
    void theScheduleStartsRuns() throws Exception {
        long end = System.currentTimeMillis() + 10_000 ;
        while( search( "job=ticking&result=SUCCESS" ).at( "/totalRuns" ).asInt() < 2 ) {
            assertThat( System.currentTimeMillis() ).isLessThan( end ) ;
            Thread.sleep( 100 ) ;
        }
        assertThat( search( "job=ticking" ).at( "/runs/0/trigger" ).asString() ).isEqualTo( "SCHEDULE" ) ;
        assertThat( search( "job=off" ).at( "/totalRuns" ).asInt() ).isZero() ;
    }

    @Test
    void historyCanBeSearchedAndDeleted() throws Exception {
        db.execute( "INSERT INTO core_job_run ( job_name, trigger_type, started_at, result, request_id ) VALUES " +
                    "( 'old-a', 'MANUAL', UTC_TIMESTAMP(), 'SUCCESS', 'r' ), " +
                    "( 'old-a', 'MANUAL', UTC_TIMESTAMP(), 'FAILURE', 'r' ), " +
                    "( 'old-b', 'MANUAL', UTC_TIMESTAMP(), 'SUCCESS', 'r' ), " +
                    "( 'old-b', 'MANUAL', UTC_TIMESTAMP(), 'RUNNING', 'r' )" ) ;
        assertThat( search( "job=~OLD-" ).at( "/totalRuns" ).asInt() ).isEqualTo( 4 ) ;
        assertThat( search( "job=old-a&job=old-b&result=SUCCESS" ).at( "/totalRuns" ).asInt() ).isEqualTo( 2 ) ;
        assertThat( search( "job=~old-&size=3&page=1" ).at( "/runs" ).size() ).isEqualTo( 1 ) ;
        assertThat( search( "job=~old-&to=2020-01-01T00:00:00Z" ).at( "/totalRuns" ).asInt() ).isZero() ;
        assertThat( search( "job=~old-&from=2020-01-01T00:00:00Z" ).at( "/totalRuns" ).asInt() ).isEqualTo( 4 ) ;

        for( String sort : List.of( "RESULT", "STARTED", "JOB", "DURATION", "STARTED_BY", "REMARKS" ) ) {
            assertThat( search( "job=~old-&sort=" + sort ).at( "/runs" ).size() ).as( sort ).isEqualTo( 4 ) ;
        }
        assertThat( search( "job=~old-&sort=JOB" ).at( "/runs/0/jobName" ).asString() ).isEqualTo( "old-a" ) ;
        assertThat( search( "job=~old-&sort=JOB&descending=true" ).at( "/runs/0/jobName" ).asString() ).isNotEqualTo( "old-a" ) ;
        assertThat( search( "job=~old-&result=SUCCESS,FAILURE,RUNNING" ).at( "/totalRuns" ).asInt() ).isEqualTo( 4 ) ;
        assertThat( search( "job=~old-&startedBy=nobody_" ).at( "/totalRuns" ).asInt() ).isZero() ;
        assertThat( search( "job=~old-&remarks=%25" ).at( "/totalRuns" ).asInt() ).isZero() ;
        assertThat( search( "job=~old-&minMillis=1e12" ).at( "/totalRuns" ).asInt() ).isZero() ;
        assertThat( call( "1", "GET", "/Job/Run?sort=password", null ).status() ).isEqualTo( 400 ) ;
        assertThat( call( "1", "DELETE", "/Job/Run?job=old-a&result=FAILURE", null ).data().asInt() ).isEqualTo( 1 ) ;
        // A run in progress is never deleted
        assertThat( call( "1", "DELETE", "/Job/Run?job=~old-", null ).data().asInt() ).isEqualTo( 2 ) ;
        assertThat( search( "job=~old-" ).at( "/totalRuns" ).asInt() ).isEqualTo( 1 ) ;
    }

    private Reply start( String job ) throws Exception {
        return call( "1", "POST", "/Job/" + job + "/Run", null ) ;
    }

    private JsonNode run( String job ) throws Exception {
        return await( start( job ).data().asLong() ) ;
    }

    // Waits for the status file too, which is written last
    private JsonNode await( long id ) throws Exception {
        long end = System.currentTimeMillis() + 10_000 ;
        while( true ) {
            JsonNode run = call( "1", "GET", "/Job/Run/" + id, null ).data() ;
            if( !"RUNNING".equals( run.at( "/result" ).asString() ) &&
                !"running".equals( status( run.at( "/jobName" ).asString() ).at( "/overall" ).asString() ) ) {
                Thread.sleep( 20 ) ;
                return run ;
            }
            assertThat( System.currentTimeMillis() ).isLessThan( end ) ;
            Thread.sleep( 20 ) ;
        }
    }

    private JsonNode search( String query ) throws Exception {
        return call( "1", "GET", "/Job/Run?" + query, null ).data() ;
    }

    private JsonNode status( String job ) throws Exception {
        return mapper.readTree( Files.readString(
                Path.of( "target/aster-home-" + TestDb.FORK,
                         "status/db-web-test-app", job + ".json" ) ) ) ;
    }
}
