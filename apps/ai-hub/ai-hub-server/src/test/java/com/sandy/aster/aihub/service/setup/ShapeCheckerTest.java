package com.sandy.aster.aihub.service.setup;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShapeCheckerTest {

    private static final String GATEWAY = """
            "type": "OLLAMA", "url": "http://localhost", "enabled": true, "cloud": false, "connectTimeoutSeconds": 5,
            "cooldownSeconds": 60, "maxParallel": 2, "rpm": 0, "rpd": 0""" ;

    private final JsonMapper mapper = new JsonMapper() ;

    private List<String> central( String json ) { return ShapeChecker.check( mapper.readTree( json ), CentralSetup.class ) ; }

    private List<String> gateway( String from, String to ) {
        return central( "{ \"gateways\": { \"studio\": { " + GATEWAY.replace( from, to ) + " } } }" ) ;
    }

    private List<String> app( String json ) { return ShapeChecker.check( mapper.readTree( json ), AppSetup.class ) ; }

    @Test
    void acceptsWhatTheHubWrites() {
        assertThat( gateway( "", "" ) ).isEmpty() ;
        assertThat( central( mapper.writeValueAsString( CentralSetup.empty() ) ) ).isEmpty() ;
        assertThat( app( """
                { "roots": { "default": { "models": [ "a" ], "localOnly": false, "cacheHours": 0 } },
                  "models": { "a": { "enabled": true, "maxParallel": 1, "timeoutSeconds": 9, "retries": 0, "reasoning": false, "reasoningEffort": null,
                    "maxOutputTokens": null, "sampler": { "temperature": 1, "topP": 0.5 }, "schema": true, "promptCaching": false, "rpm": 0, "rpd": 0,
                    "fallback": { "default": [ "b" ] } } } }""" ) ).isEmpty() ;
    }

    @Test
    void suggestsTheSettingThatWasMeant() {
        assertThat( gateway( "\"enabled\"", "\"enabledd\"" ) )
                .containsExactly( "gateways.studio has an unknown setting \"enabledd\". Did you mean \"enabled\"?" ) ;
        assertThat( gateway( "\"rpm\"", "\"RPM\"" ) ).containsExactly( "gateways.studio has an unknown setting \"RPM\". Did you mean \"rpm\"?" ) ;
        assertThat( gateway( "\"rpd\": 0", "\"rpd\": 0, \"colour\": 1" ) ).containsExactly( "gateways.studio has an unknown setting \"colour\"" ) ;
    }

    @Test
    void findsEveryMistake() {
        assertThat( central( "{ \"gateways\": { \"studio\": { \"type\": \"LLAMA\", \"enabled\": \"yes\", \"rpm\": 1.5, \"url\": 7 } } }" ) ).containsExactly(
                "gateways.studio.type must be \"OLLAMA\" or \"OPENROUTER\" or \"WHISPER\"", "gateways.studio.url must be a text in double quotes",
                "gateways.studio.enabled must be true or false, without quotes", "gateways.studio.rpm must be a whole number, without quotes",
                "gateways.studio lacks the setting \"cloud\"", "gateways.studio lacks the setting \"connectTimeoutSeconds\"",
                "gateways.studio lacks the setting \"cooldownSeconds\"", "gateways.studio lacks the setting \"maxParallel\"",
                "gateways.studio lacks the setting \"rpd\"" ) ;
    }

    @Test
    void namesTheFormThatIsExpected() {
        assertThat( central( "[]" ) ).containsExactly( "The configuration must be a group in { }" ) ;
        assertThat( central( "{ \"gateways\": [], \"models\": { \"a\": null }, \"aliases\": { \"b\": null } }" ) ).containsExactly(
                "gateways must be a group in { }", "models.a must be a group in { }", "aliases.b must be a text in double quotes" ) ;
        assertThat( gateway( "\"rpm\": 0", "\"rpm\": 99999999999" ) ).containsExactly( "gateways.studio.rpm is too large" ) ;
        assertThat( app( "{ \"roots\": { \"default\": { \"models\": \"a\", \"localOnly\": false, \"cacheHours\": 0 } } }" ) )
                .containsExactly( "roots.default.models must be a list in [ ]" ) ;
        assertThat( app( "{ \"roots\": { \"default\": { \"models\": [ \"a\", 2 ], \"localOnly\": false, \"cacheHours\": 0 } } }" ) )
                .containsExactly( "roots.default.models, entry 2, must be a text in double quotes" ) ;
    }
}
