package com.sandy.aster.gateway.service.access;

import com.sandy.aster.core.manifest.Manifest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AccessTest {

    @ParameterizedTest
    @CsvSource( {
            "GET,    /Board,                                open",
            "PUT,    /Board/Note/5/Done,                    open",
            "GET,    /%42oard/Note,                         open",
            "GET,    /Boarding,                             role:operator",
            "GET,    /,                                     role:operator",
            "GET,    /ClientDataStore/Shared/board/heading, open",
            "HEAD,   /ClientDataStore/Shared/board/heading, open",
            "PUT,    /ClientDataStore/Shared/board/heading, role:operator",
            "DELETE, /ClientDataStore/Personal/a/b,         login",
            "GET,    /NVPConfig/Notes,                      login",
            "PUT,    /NVPConfig/Notes/x,                    role:operator",
            "GET,    /Job/Run,                              login",
            "DELETE, /Job/Run,                              role:operator",
            "POST,   /Control/Tidy/FailNext,                role:operator",
    } )
    void theSamplesRulesGiveTheExpectedAccess( String method, String path, String access ) throws Exception {
        Manifest sample = Manifest.read( Path.of( "../../apps/sample-app/app.json" ) ) ;
        assertThat( new AccessRules( sample.api() ).accessTo( method, path ) ).isEqualTo( access ) ;
    }

    @Test
    void theFirstMatchingRuleWins() {
        AccessRules rules = new AccessRules( new Manifest.Api( "login", List.of(
                new Manifest.Rule( null, "/A/*/Secret", "role:x" ),
                new Manifest.Rule( null, "/A/**", "open" ) ) ) ) ;
        assertThat( rules.accessTo( "GET", "/A/1/Secret" ) ).isEqualTo( "role:x" ) ;
        assertThat( rules.accessTo( "GET", "/A/1/2/Secret" ) ).isEqualTo( "open" ) ;
        assertThat( rules.accessTo( "GET", "/B" ) ).isEqualTo( "login" ) ;
    }

    @Test
    void rolesDecide() {
        assertThat( Access.allows( "open", null ) ).isTrue() ;
        assertThat( Access.allows( "login", null ) ).isFalse() ;
        assertThat( Access.allows( "role:x", null ) ).isFalse() ;
        assertThat( Access.allows( "login", Set.of() ) ).isTrue() ;
        assertThat( Access.allows( "role:x", Set.of( "y" ) ) ).isFalse() ;
        assertThat( Access.allows( "role:x", Set.of( "x" ) ) ).isTrue() ;
    }

    @ParameterizedTest
    @ValueSource( strings = { "/", "/a/b", "/a/b/", "/a%20b", "/a..b/.well-known/x...", "/caf%C3%A9", "/100%25", "/%252e%252e/a" } )
    void plainPathsPass( String path ) {
        assertThat( PathCheck.isPlain( path ) ).isTrue() ;
    }

    @ParameterizedTest
    @ValueSource( strings = { "", "a", "//a", "/a//b", "/a/../b", "/a/..", "/a/./b", "/a/%2e%2e/b", "/a/.%2E/b", "/a/%2e",
                              "/a;v=1/b", "/a%3bb", "/a%2Fb", "/a\\b", "/a%5cb", "/a%00" } )
    void oddPathsAreRefused( String path ) {
        assertThat( PathCheck.isPlain( path ) ).isFalse() ;
    }
}
