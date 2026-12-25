package com.sandy.aster.core.manifest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ManifestTest {

    // The example in docs/design.md
    private static final String VALID = """
            {
              "contract": 1,
              "id": "sample-app",
              "name": "Sample",
              "version": "1.0.0",
              "section": "Examples",
              "server": { "port": 9101, "maxHeapMb": 256, "healthPath": "/actuator/health" },
              "spas": [
                { "id": "board", "name": "Board", "icon": "kanban", "color": "#c7f3fd", "access": "open" },
                { "id": "control", "name": "Control", "icon": "sliders", "color": "#ffddb9", "access": "login" }
              ],
              "tiles": [
                { "spa": "control", "path": "/jobs/all", "name": "Jobs", "icon": "clock", "color": "#fde9c7", "access": "role:viewer" }
              ],
              "roles": [ "viewer", "operator" ],
              "api": {
                "access": "login",
                "rules": [
                  { "methods": [ "GET" ], "path": "/Board/**", "access": "open" },
                  { "path": "/Control/**", "access": "role:operator" }
                ]
              }
            }
            """ ;

    @Test
    void readsAValidManifest() {
        Manifest m = Manifest.parse( VALID ) ;
        assertThat( m.id() ).isEqualTo( "sample-app" ) ;
        assertThat( m.spas() ).extracting( Manifest.Spa::access ).containsExactly( "open", "login" ) ;
        assertThat( m.api().rules().get( 1 ).methods() ).isEmpty() ;
        assertThat( m.api().rules().get( 1 ).access() ).isEqualTo( "role:operator" ) ;
    }

    @Test
    void readsTiles() {
        Manifest m = Manifest.parse( VALID.replace( "\"#c7f3fd\",", "\"#c7f3fd\", \"tile\": false," )
                                          .replace( ", \"access\": \"role:viewer\"", "" ) ) ;
        assertThat( m.spas() ).extracting( Manifest.Spa::tile ).containsExactly( false, true ) ;
        assertThat( m.tiles() ).containsExactly(
                new Manifest.Tile( "control", "/jobs/all", "Jobs", "clock", "#fde9c7", null ) ) ;
        String tile = "{ \"spa\": \"control\", \"path\": \"/jobs/all\", \"name\": \"Again\", \"icon\": \"x\", \"color\": \"#000000\" }, " ;
        assertThatThrownBy( () -> Manifest.parse( VALID.replace( "\"tiles\": [", "\"tiles\": [ " + tile ) ) )
                .hasMessageContaining( "Two tiles open control/jobs/all" ) ;
    }

    @Test
    void optionalPartsHaveDefaults() {
        Manifest m = Manifest.parse( VALID.replace( ", \"maxHeapMb\": 256, \"healthPath\": \"/actuator/health\"", "" ) ) ;
        assertThat( m.server() ).isEqualTo( new Manifest.Server( 9101, 256, "/actuator/health" ) ) ;

        Manifest pages = Manifest.parse( """
                { "contract": 1, "id": "p", "name": "P", "version": "1.0.0", "section": "S",
                  "spas": [ { "id": "a", "name": "A", "icon": "x", "color": "#000000", "access": "open" } ] }
                """ ) ;
        assertThat( pages.server() ).isNull() ;
        assertThat( pages.api() ).isNull() ;
        assertThat( pages.roles() ).isEmpty() ;
        assertThat( pages.tiles() ).isEmpty() ;
        assertThat( pages.spas().getFirst().tile() ).isTrue() ;
    }

    /** Each line makes one change to the valid manifest, and names a part of the message. */
    @ParameterizedTest
    @CsvSource( delimiter = '|', quoteCharacter = '`', textBlock = """
            "contract": 1                  | "contract": 2                   | contract
            "id": "sample-app"             | "id": "Sample App"              | id
            "id": "sample-app"             | "id": "gateway"                 | id
            "name": "Sample"               | "name": " "                     | name
            "version": "1.0.0"             | "version": "1.0"                | version
            "section": "Examples",         | ``                              | section
            "port": 9101                   | "port": 80                      | port
            "port": 9101                   | "port": "9101"                  | port
            "#c7f3fd"                      | "blue"                          | color
            , "access": "open" }           | }                               | access
            "access": "login",             | ``                              | access
            "access": "login",             | "access": "public",             | access
            "rules"                        | "rule"                          | rule
            [ "GET" ]                      | [ "get" ]                       | methods
            "/Control/**"                  | "Control/**"                    | path
            "role:operator"                | "role:admin"                    | role:admin
            "id": "control"                | "id": "board"                   | used twice
            "spa": "control"               | "spa": "other"                  | unknown SPA 'other'
            "/jobs/all"                    | "/jobs/../x"                    | path
            "/jobs/all"                    | "//evil.example"                | path
            "/jobs/all"                    | "/jobs?x=1"                     | path
            "role:viewer"                  | "role:king"                     | role:king
            "name": "Sample",              | "name": "A", "name": "B",       | name
            "contract": 1,                 | "contract": 1                   | not valid JSON
            """ )
    void refusesMistakes( String from, String to, String expected ) {
        assertThat( VALID ).contains( from ) ;
        String broken = VALID.replace( from, to == null ? "" : to ) ;
        assertThatThrownBy( () -> Manifest.parse( broken ) )
                .isInstanceOf( InvalidManifestException.class )
                .hasMessageContaining( expected ) ;
    }

    @Test
    void aServerNeedsApiAccessAndSomethingMustBeServed() {
        String head = "{ \"contract\": 1, \"id\": \"p\", \"name\": \"P\", \"version\": \"1.0.0\", \"section\": \"S\"" ;
        assertThatThrownBy( () -> Manifest.parse( head + ", \"server\": { \"port\": 9101 } }" ) )
                .hasMessageContaining( "api" ) ;
        assertThatThrownBy( () -> Manifest.parse( head + " }" ) )
                .isInstanceOf( InvalidManifestException.class ) ;
        assertThatThrownBy( () -> Manifest.parse( "[]" ) )
                .isInstanceOf( InvalidManifestException.class ) ;
        assertThatThrownBy( () -> Manifest.parse( "" ) )
                .isInstanceOf( InvalidManifestException.class ) ;
    }
}
