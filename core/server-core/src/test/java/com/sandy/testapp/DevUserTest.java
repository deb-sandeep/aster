package com.sandy.testapp;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles( "dev" )
@TestPropertySource( properties = { "aster.dev.user.id=1",
                                    "aster.dev.user.login-name=dev",
                                    "aster.dev.user.roles=operator" } )
class DevUserTest extends WebTestBase {

    @Test
    void devUserStandsInWithoutHeaders() throws Exception {
        assertThat( json( get( "/Operator" ) ).at( "/data" ).asString() ).isEqualTo( "dev" ) ;
    }

    @Test
    void headersWin() throws Exception {
        assertThat( get( "/Operator", "X-Aster-User-Id", "8", "X-Aster-User", "ben" )
                .statusCode() ).isEqualTo( 403 ) ;
    }
}
