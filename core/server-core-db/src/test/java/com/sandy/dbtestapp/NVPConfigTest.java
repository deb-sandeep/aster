package com.sandy.dbtestapp;

import com.sandy.aster.core.nvpconfig.NVPCfg;
import com.sandy.aster.core.nvpconfig.NVPManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

class NVPConfigTest extends DbWebTestBase {

    private static TestDb db ;

    @DynamicPropertySource
    static void database( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_nvpconfig_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
    }

    @AfterAll
    static void dropSchema() throws Exception {
        db.drop() ;
    }

    @Autowired NoteSettings settings ;
    @Autowired NVPManager manager ;
    @Autowired PlatformTransactionManager txManager ;

    @Test
    void defaultsAreSavedAndFieldsKept() {
        assertThat( settings.getColours() ).containsExactly( "red", "blue" ) ;
        assertThat( settings.getSince() ).isEqualTo( LocalDate.of( 2026, 1, 31 ) ) ;
        NVPCfg cfg = manager.getConfig( "Notes", "since" ).orElseThrow() ;
        assertThat( cfg.value() ).isEqualTo( "2026-01-31" ) ;
        assertThat( cfg.dateValue() ).isEqualTo( settings.getSince() ) ;
        assertThat( manager.getConfig( "Notes", "maxOpen" ).orElseThrow().description() )
                .isEqualTo( "Most open notes allowed" ) ;
    }

    @Test
    void aChangeReachesFieldsAndListeners() {
        List<String> heard = new ArrayList<>() ;
        manager.addChangeListener( "Notes", c -> { throw new IllegalStateException( "bad listener" ) ; } ) ;
        manager.addChangeListener( "notes", c -> heard.add( c.value() ) ) ;
        manager.setValue( "Notes", "colours", List.of( "green", "pink" ) ) ;
        assertThat( settings.getColours() ).containsExactly( "green", "pink" ) ;
        assertThat( settings.getChanges() ).extracting( NVPCfg::configName ).contains( "colours" ) ;
        assertThat( heard ).containsExactly( "green,pink" ) ;
    }

    @Test
    void aRolledBackChangeReachesNothing() {
        new TransactionTemplate( txManager ).executeWithoutResult( s -> {
            manager.setValue( "Notes", "since", LocalDate.of( 2030, 1, 1 ) ) ;
            s.setRollbackOnly() ;
        } ) ;
        assertThat( settings.getSince() ).isEqualTo( LocalDate.of( 2026, 1, 31 ) ) ;
        assertThat( manager.getConfig( "Notes", "since" ).orElseThrow().value() ).isEqualTo( "2026-01-31" ) ;
    }

    @Test
    void aFieldCanStayAsItWasAtStart() {
        manager.setValue( "Notes", "fixed", false ) ;
        assertThat( settings.isFixed() ).isTrue() ;
    }

    @Test
    void concurrentFirstUseCreatesOneSetting() throws Exception {
        try( var pool = Executors.newFixedThreadPool( 8 ) ) {
            Callable<String> first = () -> manager.getConfig( "Race", "x", 1 ).value() ;
            for( var f : pool.invokeAll( Collections.nCopies( 16, first ) ) ) {
                assertThat( f.get() ).isEqualTo( "1" ) ;
            }
        }
        assertThat( manager.getGroup( "Race" ) ).hasSize( 1 ) ;
    }

    @Test
    void apiChecksUserNameAndValue() throws Exception {
        String path = "/NVPConfig/Notes/maxOpen" ;
        assertThat( call( GUEST, "GET", "/NVPConfig/Notes", null ).data().size() ).isEqualTo( 4 ) ;
        assertThat( call( GUEST, "PUT", path, "{\"value\":\"9\"}" ).status() ).isEqualTo( 401 ) ;
        Reply bad = call( "1", "PUT", path, "{\"value\":\"many\"}" ) ;
        assertThat( bad.status() ).isEqualTo( 400 ) ;
        assertThat( bad.message() ).isEqualTo( "maxOpen: 'many' is not a valid Integer" ) ;
        assertThat( call( "1", "PUT", path, "{}" ).status() ).isEqualTo( 400 ) ;
        assertThat( call( "1", "PUT", "/NVPConfig/Notes/nope", "{\"value\":\"1\"}" ).status() ).isEqualTo( 404 ) ;
        assertThat( call( "1", "PUT", path, "{\"value\":\"9\"}" ).status() ).isEqualTo( 200 ) ;
        assertThat( settings.getMaxOpen() ).isEqualTo( 9 ) ;
    }
}
