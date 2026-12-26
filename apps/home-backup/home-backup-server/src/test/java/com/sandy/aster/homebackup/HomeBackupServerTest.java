package com.sandy.aster.homebackup;

import com.sandy.aster.homebackup.service.database.DatabaseSettings;
import com.sandy.aster.core.manifest.Manifest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;

/** Calls the running server over HTTP. The programs it runs are stand-ins. */
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = "aster.home=target/aster-home" )
class HomeBackupServerTest {

    private static final Path FOLDER = Path.of( "target/backup-test" ).toAbsolutePath() ;
    private static final Path REPOSITORY = FOLDER.resolve( "repository" ) ;
    private static final Path ARCHIVE = FOLDER.resolve( "archive" ) ;

    private static TestDb db ;

    @DynamicPropertySource
    static void setup( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_home_backup_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;

        FileSystemUtils.deleteRecursively( FOLDER ) ;
        Files.createDirectories( REPOSITORY ) ;
        Files.createDirectories( ARCHIVE ) ;
        Files.writeString( FOLDER.resolve( "password" ), "x" ) ;
        // The stand-ins know the folder by this wrapper
        for( String program : new String[]{ "mariadb", "mariadb-dump", "restic" } ) {
            Path script = FOLDER.resolve( program ) ;
            Files.writeString( script, "#!/bin/sh\nexport TEST_FOLDER='" + FOLDER + "'\nexec sh '" +
                               Path.of( "src/test/resources/programs", program ).toAbsolutePath() + "' \"$@\"\n" ) ;
            script.toFile().setExecutable( true ) ;
            registry.add( "home-backup.programs." + program, script::toString ) ;
        }
        String database = "home-backup.database." ;
        registry.add( database + "repository", REPOSITORY::toString ) ;
        registry.add( database + "password-file", () -> FOLDER.resolve( "password" ).toString() ) ;
        registry.add( database + "servers.first.credentials-file", () -> "/none/first.cnf" ) ;
        registry.add( database + "servers.first.databases", () -> "one" ) ;
        registry.add( database + "servers.second.credentials-file", () -> "/none/second.cnf" ) ;
        registry.add( database + "servers.second.databases", () -> "two" ) ;
        registry.add( database + "restore-test.credentials-file", () -> "/none/test.cnf" ) ;
        registry.add( database + "restore-test.schema-prefix", () -> "aster_try_" ) ;
        registry.add( "home-backup.screenshots.archive", ARCHIVE::toString ) ;
        registry.add( "aster.jobs.databases.active", () -> "true" ) ;
        registry.add( "aster.jobs.study-sessions.active", () -> "true" ) ;
        registry.add( "home-backup.study.database", () -> "two" ) ;
        registry.add( "aster.jobs.restore-test.active", () -> "true" ) ;
    }

    @AfterAll
    static void dropSchema() throws Exception {
        db.drop() ;
    }

    @LocalServerPort int port ;
    @Autowired ObjectMapper mapper ;
    @Autowired Environment env ;
    @Autowired DatabaseSettings settings ;

    private final HttpClient client = HttpClient.newHttpClient() ;

    @BeforeEach
    void noResults() throws Exception {
        db.execute( "DELETE FROM backup_result" ) ;
        FileSystemUtils.deleteRecursively( ARCHIVE ) ;
        Files.createDirectories( ARCHIVE ) ;
    }

    @Test
    void theManifestMatchesTheServer() throws Exception {
        Manifest manifest = Manifest.read( Path.of( "../app.json" ) ) ;
        assertThat( manifest.id() ).isEqualTo( env.getProperty( "aster.app-id" ) ) ;
        assertThat( Files.readString( Path.of( "src/main/resources/config/application.properties" ) ) )
                .contains( "server.port=" + manifest.server().port() + "\n" ) ;
    }

    @Test
    void databasesAreBackedUpAndCanBeRestored() throws Exception {
        assertThat( kind( "databases" ).at( "/status/state" ).asString() ).isEqualTo( "NEVER" ) ;
        assertThat( run( "freshness" ).at( "/result" ).asString() ).isEqualTo( "FAILURE" ) ;

        JsonNode backup = run( "databases" ) ;
        assertThat( backup.at( "/result" ).asString() ).as( backup.toString() ).isEqualTo( "SUCCESS" ) ;
        assertThat( Files.readString( REPOSITORY.resolve( "one" ) ) ).contains( "INSERT" ) ;
        assertThat( Files.readString( REPOSITORY.resolve( "calls" ) ) )
                .contains( "unlock", "--tag mariadb --tag two", "--keep-daily 14 --keep-weekly 8 --keep-monthly 12 --prune --retry-lock 10m" ) ;
        try( var left = Files.list( Path.of( "target/aster-home/data/home-backup/work" ) ) ) {
            assertThat( left ).isEmpty() ;
        }
        JsonNode state = kind( "databases" ) ;
        assertThat( state.at( "/status/state" ).asString() ).isEqualTo( "OK" ) ;
        assertThat( state.at( "/nextRun" ).asString() ).isNotBlank() ;

        JsonNode databases = get( "/Database" ) ;
        assertThat( databases.at( "/databases/0/restorePoints" ).size() ).isEqualTo( 1 ) ;
        assertThat( databases.at( "/databases/0/restorePoints/0/takenAt" ).asString() )
                .isEqualTo( "2026-01-01T21:34:05.678Z" ) ;
        assertThat( databases.at( "/error" ).isNull() ).isTrue() ;
        assertThat( get( "/Result/databases" ).size() ).isEqualTo( 2 ) ;

        assertThat( run( "databases" ).at( "/result" ).asString() ).isEqualTo( "SUCCESS" ) ;
        db.execute( "UPDATE backup_result SET success = FALSE WHERE item = 'two' ORDER BY id DESC LIMIT 1" ) ;
        JsonNode runs = get( "/Result/databases/Run" ) ;
        assertThat( runs.size() ).isEqualTo( 2 ) ;
        assertThat( runs.at( "/0/success" ).asBoolean() ).isFalse() ;
        assertThat( runs.at( "/1/success" ).asBoolean() ).isTrue() ;
        assertThat( runs.at( "/0/results/0/item" ).asString() ).isEqualTo( "one" ) ;
        assertThat( runs.at( "/0/results/1/item" ).asString() ).isEqualTo( "two" ) ;
        assertThat( runs.at( "/0/bytes" ).asLong() )
                .isEqualTo( runs.at( "/0/results/0/bytes" ).asLong() + runs.at( "/0/results/1/bytes" ).asLong() ) ;
        assertThat( get( "/Result/databases/Run?count=1" ).size() ).isEqualTo( 1 ) ;
        assertThat( get( "/Result/none/Run" ).size() ).isZero() ;

        // The stand-in's restore points are all of one day in the past, so today's good run isn't shown
        JsonNode shown = get( "/Database/Run" ) ;
        assertThat( shown.size() ).isEqualTo( 1 ) ;
        assertThat( shown.at( "/0/success" ).asBoolean() ).isFalse() ;
        db.execute( "UPDATE backup_result SET run_started_at = '2026-01-01 21:34:00' WHERE id IN ( " +
                    runs.at( "/1/results/0/id" ).asLong() + ", " + runs.at( "/1/results/1/id" ).asLong() + " )" ) ;
        assertThat( get( "/Database/Run" ).size() ).isEqualTo( 2 ) ;
        // An old failure whose day has no restore point
        db.execute( "UPDATE backup_result SET run_started_at = '2025-06-01 21:34:00' WHERE id IN ( " +
                    runs.at( "/0/results/0/id" ).asLong() + ", " + runs.at( "/0/results/1/id" ).asLong() + " )" ) ;
        assertThat( get( "/Database/Run" ).size() ).isEqualTo( 1 ) ;

        JsonNode test = run( "restore-test" ) ;
        assertThat( test.at( "/result" ).asString() ).as( test.toString() ).isEqualTo( "SUCCESS" ) ;
        assertThat( Files.readString( FOLDER.resolve( "loaded-aster_try_one.sql" ) ) )
                .startsWith( "SET FOREIGN_KEY_CHECKS=0;\n" ).contains( "INSERT" ).doesNotContain( "USE " ) ;
        assertThat( get( "/Result/restore-test" ).at( "/0/message" ).asString() )
                .isEqualTo( "1 tables, 2 rows, all as at the source" ) ;
    }

    @Test
    void anOldBackupIsNoticed() throws Exception {
        run( "databases" ) ;
        image( LocalDateTime.now().minusHours( 1 ) ) ;
        assertThat( run( "freshness" ).at( "/result" ).asString() ).isEqualTo( "SUCCESS" ) ;

        db.execute( "UPDATE backup_result SET ended_at = '2020-01-01' WHERE item = 'two'" ) ;
        assertThat( kind( "databases" ).at( "/status/state" ).asString() ).isEqualTo( "STALE" ) ;
        JsonNode run = run( "freshness" ) ;
        assertThat( run.at( "/result" ).asString() ).isEqualTo( "FAILURE" ) ;
        assertThat( run.toString() ).contains( "26 hours: two" ).doesNotContain( "Screenshots:" ) ;
    }

    @Test
    void aNewDatabaseGetsTimeForItsFirstBackup() throws Exception {
        run( "databases" ) ;
        image( LocalDateTime.now().minusHours( 1 ) ) ;
        db.execute( "DELETE FROM backup_result WHERE item = 'two'" ) ;
        assertThat( kind( "databases" ).at( "/status/state" ).asString() ).isEqualTo( "WAITING" ) ;
        assertThat( kind( "databases" ).at( "/status/headline" ).asString() )
                .isEqualTo( "Waiting for the first backup: two" ) ;
        assertThat( run( "freshness" ).at( "/result" ).asString() ).isEqualTo( "SUCCESS" ) ;

        // Another one that is too old is still noticed
        db.execute( "UPDATE backup_result SET ended_at = '2020-01-01' WHERE item = 'one'" ) ;
        assertThat( run( "freshness" ).toString() ).contains( "26 hours: one" ) ;

        // The time is over
        ReflectionTestUtils.setField( settings, "maxAgeHours", 0 ) ;
        try {
            assertThat( run( "freshness" ).toString() ).contains( "Never backed up: two" ) ;
        }
        finally {
            ReflectionTestUtils.setField( settings, "maxAgeHours", 26 ) ;
        }

        // A first backup that failed isn't new any more
        run( "databases" ) ;
        db.execute( "UPDATE backup_result SET success = FALSE WHERE item = 'two'" ) ;
        assertThat( run( "freshness" ).toString() ).contains( "Never backed up: two" ) ;
    }

    @Test
    void screenshotsAreShown() throws Exception {
        assertThat( kind( "screenshots" ).at( "/status/state" ).asString() ).isEqualTo( "NEVER" ) ;
        image( LocalDateTime.of( 2026, 1, 31, 23, 55 ) ) ;
        image( LocalDateTime.of( 2026, 2, 1, 0, 0 ) ) ;
        image( LocalDateTime.of( 2026, 2, 1, 0, 5 ) ) ;
        Files.writeString( ARCHIVE.resolve( "2026-02/index.html" ), "not an image" ) ;
        Files.writeString( ARCHIVE.resolve( "2026-02/._2026-02-01 000000.png" ), "not one either" ) ;

        JsonNode summary = get( "/Screenshot" ) ;
        assertThat( summary.at( "/count" ).asInt() ).isEqualTo( 3 ) ;
        assertThat( summary.at( "/newest" ).asString() ).isEqualTo( "2026-02-01T00:05:00" ) ;
        assertThat( summary.at( "/months/0/month" ).asString() ).isEqualTo( "2026-02" ) ;
        assertThat( get( "/Screenshot/Month/2026-02" ).at( "/days" ).toString() )
                .isEqualTo( "{\"2026-02-01\":[\"000000\",\"000500\"]}" ) ;
        assertThat( kind( "screenshots" ).at( "/status/state" ).asString() ).isEqualTo( "STALE" ) ;

        // A new image shows at once, although the months are kept in memory
        image( LocalDateTime.of( 2026, 2, 1, 0, 10 ) ) ;
        assertThat( get( "/Screenshot" ).at( "/count" ).asInt() ).isEqualTo( 4 ) ;

        HttpResponse<String> image = call( "GET", "/Screenshot/Image/2026-02-01/000500" ) ;
        assertThat( image.statusCode() ).isEqualTo( 200 ) ;
        assertThat( image.body() ).isEqualTo( "image" ) ;
        assertThat( image.headers().firstValue( "Content-Type" ) ).contains( "image/png" ) ;
        assertThat( image.headers().firstValue( "Cache-Control" ).orElse( "" ) ).contains( "private" ) ;
    }

    @Test
    void sessionsAreMatchedWithScreenshots() throws Exception {
        sessions( "1\t2026-01-31 23:50:00\t2026-02-01 00:03:00\t600\tTheory\t7\tLight\tSome Physics",
                  "2\t2026-02-01 10:00:00\t2026-02-01 10:30:00\t1200\tExercise\t8\tNumbers\tSome Maths",
                  "3\t2026-02-01 11:00:00\t2026-02-01 11:30:00\t1500\tExam\tNULL\tNULL\tNULL" ) ;
        assertThat( run( "study-sessions" ).at( "/remarks" ).asString() )
                .isEqualTo( "3 sessions, 3 new or changed, 0 removed" ) ;
        for( LocalDateTime at : new LocalDateTime[]{
                LocalDateTime.of( 2026, 1, 31, 23, 45 ), LocalDateTime.of( 2026, 1, 31, 23, 50, 1 ),
                LocalDateTime.of( 2026, 1, 31, 23, 55 ),
                LocalDateTime.of( 2026, 2, 1, 0, 0 ), LocalDateTime.of( 2026, 2, 1, 0, 5 ),
                LocalDateTime.of( 2026, 2, 1, 0, 10 ), LocalDateTime.of( 2026, 2, 1, 10, 40 ) } ) image( at ) ;

        JsonNode journey = get( "/Study" ) ;
        assertThat( journey.at( "/days" ).size() ).isEqualTo( 2 ) ;
        assertThat( journey.at( "/days/0/image" ).asString() ).isEqualTo( "235500" ) ;
        assertThat( journey.at( "/days/1/seconds" ).asInt() ).isEqualTo( 2700 ) ;
        assertThat( journey.at( "/days/1/subjects/Some Maths" ).asInt() ).isEqualTo( 1200 ) ;
        assertThat( journey.at( "/topics/0/name" ).asString() ).isEqualTo( "Numbers" ) ;
        assertThat( journey.at( "/topics" ).size() ).isEqualTo( 2 ) ;

        // Across midnight, without the dashboards at the start and after the end
        assertThat( get( "/Study/Topic/7" ).at( "/sessions/0/images" ).toString() )
                .isEqualTo( "[\"2026-01-31 235500\",\"2026-02-01 000000\"]" ) ;
        // The film of a day has them
        assertThat( get( "/Study/Day/2026-01-31" ).at( "/sessions/0/images" ).toString() )
                .isEqualTo( "[\"2026-01-31 235001\",\"2026-01-31 235500\",\"2026-02-01 000000\",\"2026-02-01 000500\"]" ) ;
        JsonNode day = get( "/Study/Day/2026-02-01" ) ;
        assertThat( day.at( "/times" ).size() ).isEqualTo( 4 ) ;
        assertThat( day.at( "/sessions" ).size() ).isEqualTo( 2 ) ;
        assertThat( day.at( "/sessions/0/startedAt" ).asString() ).isEqualTo( "2026-02-01T10:00:00" ) ;
        assertThat( day.at( "/sessions/0/images" ).size() ).isZero() ;
        assertThat( day.at( "/previous" ).asString() ).isEqualTo( "2026-01-31" ) ;
        assertThat( call( "GET", "/Study/Day/2020-01-01" ).statusCode() ).isEqualTo( 404 ) ;
        assertThat( call( "GET", "/Study/Topic/99" ).statusCode() ).isEqualTo( 404 ) ;

        sessions( "1\t2026-01-31 23:50:00\t2026-02-01 00:03:00\t660\tTheory\t7\tLight\tSome Physics",
                  "2\t2026-02-01 10:00:00\t2026-02-01 10:30:00\t1200\tExercise\t8\tNumbers\tSome Maths" ) ;
        assertThat( run( "study-sessions" ).at( "/remarks" ).asString() )
                .isEqualTo( "2 sessions, 1 new or changed, 1 removed" ) ;

        // Nothing found: what is known stays
        sessions() ;
        assertThat( run( "study-sessions" ).at( "/result" ).asString() ).isEqualTo( "FAILURE" ) ;
        assertThat( get( "/Study/Topic/7" ).at( "/topic/seconds" ).asInt() ).isEqualTo( 660 ) ;
    }

    @Test
    void onlyScreenshotsAreServed() throws Exception {
        Files.writeString( FOLDER.resolve( "secret.png" ), "secret" ) ;
        for( String path : new String[]{ "/Image/2026-02-01/999999", "/Image/2026-02-30/000000",
                                         "/Image/2026-02-01/000000", "/Image/..%2F..%2Fsecret/x",
                                         "/Image/2026-02-01/..%2F..%2F..%2Fpassword",
                                         "/Month/2026-13", "/Month/incoming", "/Month/..%2F" } ) {
            assertThat( call( "GET", "/Screenshot" + path ).statusCode() ).as( path ).isIn( 400, 404 ) ;
        }
    }

    // ---------------- Helpers ------------------------------------------------

    private void sessions( String... rows ) throws Exception {
        Files.writeString( FOLDER.resolve( "sessions" ), String.join( "\n", rows ) ) ;
    }

    private void image( LocalDateTime at ) throws Exception {
        String name = at.format( DateTimeFormatter.ofPattern( "yyyy-MM-dd HHmmss" ) ) + ".png" ;
        Path folder = Files.createDirectories( ARCHIVE.resolve( name.substring( 0, 7 ) ) ) ;
        Files.writeString( folder.resolve( name ), "image" ) ;
    }

    private JsonNode kind( String id ) throws Exception {
        for( JsonNode kind : get( "/Overview" ) ) {
            if( kind.at( "/id" ).asString().equals( id ) ) return kind ;
        }
        throw new AssertionError( "No kind " + id ) ;
    }

    private JsonNode run( String job ) throws Exception {
        long id = mapper.readTree( call( "POST", "/Job/" + job + "/Run" ).body() ).at( "/data" ).asLong() ;
        for( int i = 0; i < 200; i++ ) {
            JsonNode run = get( "/Job/Run/" + id ) ;
            if( !run.at( "/result" ).asString().equals( "RUNNING" ) ) return run ;
            Thread.sleep( 50 ) ;
        }
        throw new AssertionError( "The run didn't end" ) ;
    }

    private JsonNode get( String path ) throws Exception {
        HttpResponse<String> response = call( "GET", path ) ;
        assertThat( response.statusCode() ).as( path + " " + response.body() ).isEqualTo( 200 ) ;
        return mapper.readTree( response.body() ).at( "/data" ) ;
    }

    private HttpResponse<String> call( String method, String path ) throws Exception {
        return client.send( HttpRequest.newBuilder( URI.create( "http://127.0.0.1:" + port + path ) )
                                    .header( "X-Aster-User-Id", "1" )
                                    .header( "X-Aster-User", "asha" )
                                    .header( "X-Aster-Roles", "operator" )
                                    .method( method, HttpRequest.BodyPublishers.noBody() ).build(),
                            HttpResponse.BodyHandlers.ofString() ) ;
    }
}
