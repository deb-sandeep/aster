package com.sandy.aster.core.alert.internal;

import com.sandy.aster.core.alert.Alert;
import com.sandy.aster.core.alert.Severity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlertFilesTest {

    @TempDir Path home ;
    private final ObjectMapper mapper = new ObjectMapper() ;

    @Test
    void theFilesSortInTheOrderOfTheEvents() throws Exception {
        Path folder = home.resolve( "alerts/x" ) ;
        AlertFiles alerts = new AlertFiles( folder, mapper ) ;
        alerts.raise( Alert.of( Severity.WARNING, "disk", "Disk almost full" )
                           .withDetail( "5 GB left" ).withLink( "main/disk?a=1" ).withRole( "operator" ) ) ;
        for( int i = 0; i < 20; i++ ) alerts.resolve( "disk" ) ;

        List<JsonNode> events = new ArrayList<>() ;
        try( var files = Files.list( folder ) ) {
            for( Path f : files.sorted().toList() ) {
                assertThat( f.toString() ).endsWith( ".json" ) ;
                events.add( mapper.readTree( Files.readString( f ) ) ) ;
            }
        }
        assertThat( events ).hasSize( 21 ) ;
        JsonNode first = events.getFirst() ;
        assertThat( List.of( "event", "key", "severity", "title", "detail", "link", "role" ).stream()
                        .map( f -> first.path( f ).asString() ) )
                .containsExactly( "raise", "disk", "warning", "Disk almost full", "5 GB left", "main/disk?a=1", "operator" ) ;
        assertThat( events.stream().map( e -> Instant.parse( e.path( "at" ).asString() ) ) )
                .isSorted().doesNotHaveDuplicates() ;
    }

    @Test
    void aReportThatCannotBeWrittenDoesNotFail() throws Exception {
        Path file = Files.writeString( home.resolve( "file" ), "" ) ;
        new AlertFiles( file.resolve( "x" ), mapper ).resolve( "disk" ) ;
    }

    @ParameterizedTest
    @ValueSource( strings = { "/x", "https://x", "a/../b", "a//b", "javascript:x" } )
    void aLinkStaysInTheApplication( String link ) {
        Alert alert = Alert.of( Severity.INFO, "k", "t" ) ;
        assertThatThrownBy( () -> alert.withLink( link ) ).isInstanceOf( IllegalArgumentException.class ) ;
    }
}
