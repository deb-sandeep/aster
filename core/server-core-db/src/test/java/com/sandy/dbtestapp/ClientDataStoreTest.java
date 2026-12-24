package com.sandy.dbtestapp;

import com.sandy.aster.core.clientdata.ClientDataStore;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.node.IntNode;

import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class ClientDataStoreTest extends DbWebTestBase {

    private static TestDb db ;

    @DynamicPropertySource
    static void database( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_clientdata_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
    }

    @AfterAll
    static void dropSchema() throws Exception {
        db.drop() ;
    }

    private static final String STORE = "/ClientDataStore/" ;

    @Autowired ClientDataStore store ;

    @Test
    void scopesAndUsersAreKeptApart() throws Exception {
        call( GUEST, "PUT", STORE + "Shared/board/title", "\"All\"" ) ;
        call( "1", "PUT", STORE + "Personal/board/title", "{\"a\":[1,2]}" ) ;
        call( "2", "PUT", STORE + "Personal/board/title", "\"Two\"" ) ;

        assertThat( call( "2", "GET", STORE + "Shared/board/title", null ).data().at( "/value" ).asString() )
                .isEqualTo( "All" ) ;
        assertThat( call( "1", "GET", STORE + "Personal/board/title", null ).data().at( "/value/a/1" ).asInt() )
                .isEqualTo( 2 ) ;
        call( "1", "DELETE", STORE + "Personal/SuperCluster/board", null ) ;
        assertThat( call( "1", "GET", STORE + "Personal/board/title", null ).data().isNull() ).isTrue() ;
        assertThat( call( "2", "GET", STORE + "Personal/board", null ).data().size() ).isEqualTo( 1 ) ;
    }

    @Test
    void personalDataNeedsAUser() throws Exception {
        assertThat( call( GUEST, "GET", STORE + "Personal/x", null ).status() ).isEqualTo( 401 ) ;
        assertThat( call( "1", "GET", STORE + "Other/x", null ).status() ).isEqualTo( 404 ) ;
    }

    @Test
    void superClusterMatchesWholeSegments() throws Exception {
        for( String c : new String[]{ "a_b", "a_b.c", "A_B.c.d", "a_bus", "axb.c" } ) {
            call( "3", "PUT", STORE + "Personal/" + c + "/k", "1" ) ;
        }
        assertThat( call( "3", "GET", STORE + "Personal/SuperCluster/a_b", null ).data().size() ).isEqualTo( 3 ) ;
    }

    @Test
    void overwritingIgnoresCaseAndKeepsCreationTime() throws Exception {
        Reply first = call( "4", "PUT", STORE + "Personal/main/k", "1" ) ;
        Thread.sleep( 5 ) ;
        Reply second = call( "4", "PUT", STORE + "Personal/MAIN/k", "2" ) ;
        assertThat( second.data().at( "/id" ) ).isEqualTo( first.data().at( "/id" ) ) ;
        assertThat( second.data().at( "/value" ).asInt() ).isEqualTo( 2 ) ;
        assertThat( second.data().at( "/createdAt" ) ).isEqualTo( first.data().at( "/createdAt" ) ) ;
        assertThat( second.data().at( "/updatedAt" ) ).isNotEqualTo( first.data().at( "/updatedAt" ) ) ;
    }

    @Test
    void badInputIsRejected() throws Exception {
        assertThat( call( "5", "PUT", STORE + "Personal/c/k", "null" ).status() ).isEqualTo( 400 ) ;
        assertThat( call( "5", "PUT", STORE + "Personal/c/k", "{oops" ).status() ).isEqualTo( 400 ) ;
        assertThat( call( "5", "PUT", STORE + "Personal/c./k", "1" ).status() ).isEqualTo( 400 ) ;
        String big = "\"" + "x".repeat( 256 * 1024 ) + "\"" ;
        assertThat( call( "5", "PUT", STORE + "Personal/c/k", big ).message() ).contains( "256 KB" ) ;
    }

    @Test
    void concurrentWritersOfANewKeyAllSucceed() throws Exception {
        try( var pool = Executors.newFixedThreadPool( 8 ) ) {
            var writes = IntStream.range( 0, 16 )
                    .mapToObj( i -> pool.submit( () -> store.put( 6, "race", "k", IntNode.valueOf( i ) ) ) )
                    .toList() ;
            for( var w : writes ) w.get() ;
        }
        assertThat( store.getCluster( 6, "race" ) ).hasSize( 1 ) ;
    }
}
