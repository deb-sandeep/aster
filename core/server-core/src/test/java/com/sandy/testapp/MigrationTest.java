package com.sandy.testapp;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.sql.SQLException;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MigrationTest {

    private TestDb db ;

    @BeforeEach
    void createSchema() throws Exception {
        db = TestDb.fresh( "aster_migration_test" ) ;
    }

    @AfterEach
    void dropSchema() throws Exception {
        db.drop() ;
    }

    @Test
    void emptySchemaGetsBothSetsOfTablesOnce() throws Exception {
        Instant at = Instant.parse( "2026-01-31T14:05:09.123Z" ) ;
        try( var ctx = start() ) {
            Note note = new Note() ;
            note.setText( "\u0928\u092e\u0938\u094d\u0924\u0947 \uD83D\uDE00" ) ;
            note.setCreatedAt( at ) ;
            ctx.getBean( NoteRepo.class ).save( note ) ;
        }
        assertThat( migrations( "core_schema_history" ) ).isEqualTo( "1" ) ;
        assertThat( migrations( "flyway_schema_history" ) ).isEqualTo( "1" ) ;
        // Stored in UTC, whatever the machine's time zone
        assertThat( db.value( "SELECT CAST( created_at AS CHAR ) FROM note" ) )
                .isEqualTo( "2026-01-31 14:05:09.123" ) ;

        try( var ctx = start() ) {
            Note note = ctx.getBean( NoteRepo.class ).findAll().iterator().next() ;
            assertThat( note.getCreatedAt() ).isEqualTo( at ) ;
            assertThat( note.getText() ).endsWith( "\uD83D\uDE00" ) ;
        }
        assertThat( migrations( "core_schema_history" ) ).isEqualTo( "1" ) ;
        assertThat( migrations( "flyway_schema_history" ) ).isEqualTo( "1" ) ;
    }

    @Test
    void existingTablesAreKept() throws Exception {
        db.execute( "CREATE TABLE legacy ( id INT )" ) ;
        db.execute( "INSERT INTO legacy VALUES ( 42 )" ) ;
        start().close() ;
        assertThat( db.value( "SELECT id FROM legacy" ) ).isEqualTo( "42" ) ;
        assertThat( migrations( "core_schema_history" ) ).isEqualTo( "1" ) ;
        assertThat( migrations( "flyway_schema_history" ) ).isEqualTo( "1" ) ;
    }

    @Test
    void clientDataNamesIgnoreCasePerOwner() throws Exception {
        start().close() ;
        insertClientData( 0, "board.main" ) ;
        insertClientData( 7, "board.main" ) ;
        assertThatThrownBy( () -> insertClientData( 0, "Board.Main" ) )
                .isInstanceOf( SQLException.class )
                .hasMessageContaining( "Duplicate" ) ;
    }

    private void insertClientData( int owner, String cluster ) throws SQLException {
        db.execute( "INSERT INTO core_client_data " +
                    "( owner_id, cluster_name, data_key, data_value, created_at, updated_at ) VALUES ( " +
                    owner + ", '" + cluster + "', 'k', '1', UTC_TIMESTAMP(), UTC_TIMESTAMP() )" ) ;
    }

    // Leaves out the baseline row that Flyway adds for a schema with tables
    private String migrations( String table ) throws SQLException {
        return db.value( "SELECT COUNT(*) FROM " + table + " WHERE type = 'SQL' AND success" ) ;
    }

    private ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder( TestApp.class )
                .web( WebApplicationType.NONE )
                .properties( "aster.app-id=db-test-app",
                             "aster.home=target/aster-home-${test.fork:f0}",
                             "spring.datasource.url=" + db.url(),
                             "spring.datasource.username=" + db.username(),
                             "spring.datasource.password=" + db.password() )
                .run() ;
    }
}
