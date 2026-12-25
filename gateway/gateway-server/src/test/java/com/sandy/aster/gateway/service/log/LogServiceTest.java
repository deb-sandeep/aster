package com.sandy.aster.gateway.service.log;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.log.LogService.LogFile;
import com.sandy.aster.gateway.service.log.LogService.LogPart;
import com.sandy.aster.gateway.service.log.LogService.SearchResult;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.registry.HostedApp;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LogServiceTest {

    private static final String OLD = "app.log.2026-12-24.0.gz" ;

    @TempDir Path home ;
    private final AppRegistry registry = mock() ;
    private final AuditService audit = mock() ;
    private LogService logs ;
    private Path folder ;

    @BeforeEach
    void anApplication() throws IOException {
        when( registry.find( "demo" ) ).thenReturn( Optional.of( mock( HostedApp.class ) ) ) ;
        logs = new LogService( new AsterProperties( "gateway", home, null ), registry, audit ) ;
        folder = Files.createDirectories( home.resolve( "logs/demo" ) ) ;
    }

    private static String entry( int n, String level, String text ) {
        return "2026-12-25 10:%02d:%02d.000 %-5s [req%d] Thing - %s\n".formatted( n / 60 % 60, n % 60, level, n, text ) ;
    }

    private void append( String text ) throws IOException {
        Files.writeString( folder.resolve( "app.log" ), text, StandardOpenOption.CREATE, StandardOpenOption.APPEND ) ;
    }

    private void pack( String name, String text ) throws IOException {
        try( OutputStream out = new GZIPOutputStream( Files.newOutputStream( folder.resolve( name ) ) ) ) {
            out.write( text.getBytes() ) ;
        }
    }

    @Test
    void readsEntriesWithTheirStackTraces() throws IOException {
        append( entry( 1, "INFO", "Größe" ) + entry( 2, "ERROR", "Oh" ) + "java.lang.X: y\n\tat z\n" + entry( 3, "WARN", "Hm" ) ) ;
        LogPart all = logs.readBefore( "demo", "app.log", null, null ) ;
        assertThat( all.start() ).isZero() ;
        assertThat( all.entries() ).extracting( LogEntry::level ).containsExactly( "INFO", "ERROR", "WARN" ) ;
        assertThat( all.entries().get( 1 ).text() ).endsWith( "Oh\njava.lang.X: y\n\tat z" ) ;
        assertThat( all.entries().get( 1 ).requestId() ).isEqualTo( "req2" ) ;
        assertThat( logs.readBefore( "demo", "app.log", null, "ERROR" ).entries() ).hasSize( 1 ) ;
        assertThat( logs.readBefore( "demo", "app.log", null, "WARN" ).entries() ).hasSize( 2 ) ;
    }

    @Test
    void goesBackThroughALongFile() throws IOException {
        StringBuilder text = new StringBuilder() ;
        // Characters of several bytes, wherever a part happens to begin
        for( int i = 0; i < 6000; i++ ) text.append( entry( i, i == 7 ? "ERROR" : "INFO", "Nr " + i + " " + "ü€".repeat( 40 ) ) ) ;
        append( text.toString() ) ;

        List<LogEntry> found = new ArrayList<>() ;
        Long before = null ;
        int parts = 0 ;
        do {
            LogPart part = logs.readBefore( "demo", "app.log", before, null ) ;
            found.addAll( 0, part.entries() ) ;
            before = part.start() ;
            parts++ ;
        } while( before > 0 ) ;
        assertThat( parts ).isGreaterThan( 3 ) ;
        assertThat( found ).hasSize( 6000 ) ;
        assertThat( String.join( "\n", found.stream().map( LogEntry::text ).toList() ) + "\n" ).isEqualTo( text.toString() ) ;

        // A filter looks further back by itself
        assertThat( logs.readBefore( "demo", "app.log", null, "ERROR" ).entries() ).hasSize( 1 ) ;
    }

    @Test
    void followsAFile() throws IOException {
        append( entry( 1, "INFO", "One" ) ) ;
        LogPart first = logs.readBefore( "demo", "app.log", null, null ) ;
        assertThat( after( first ).entries() ).isEmpty() ;

        String two = entry( 2, "INFO", "Two" ) ;
        append( two.substring( 0, 40 ) ) ;
        LogPart half = after( first ) ;
        assertThat( half.entries() ).isEmpty() ;
        append( two.substring( 40 ) ) ;
        LogPart second = after( half ) ;
        assertThat( second.entries() ).extracting( LogEntry::text ).containsExactly( two.strip() ) ;

        // Core starts a new file
        Files.move( folder.resolve( "app.log" ), folder.resolve( "app.log.2026-12-25.0" ) ) ;
        append( entry( 3, "INFO", "Three, in a file that is longer than the one before" ) + entry( 4, "INFO", "Four" ) + two ) ;
        LogPart third = after( second ) ;
        assertThat( third.restarted() ).isTrue() ;
        assertThat( third.entries() ).hasSize( 3 ) ;

        logs.clean( "demo" ) ;
        append( entry( 5, "INFO", "Five" ) ) ;
        LogPart fourth = after( third ) ;
        assertThat( fourth.restarted() ).isTrue() ;
        assertThat( fourth.entries() ).hasSize( 1 ) ;
    }

    private LogPart after( LogPart part ) {
        return logs.readAfter( "demo", "app.log", part.end(), part.key(), null ) ;
    }

    @Test
    void searchesAllFilesNewestFirst() throws IOException {
        append( entry( 1, "INFO", "Backup begins" ) + entry( 2, "ERROR", "backup failed" ) + "at place\n" + entry( 3, "INFO", "Other" ) ) ;
        pack( OLD, entry( 4, "WARN", "Old BACKUP" ) ) ;
        SearchResult all = logs.search( "demo", " Backup ", null, null ) ;
        assertThat( all.hasMore() ).isFalse() ;
        assertThat( all.found() ).extracting( f -> f.file() + " " + f.entry().requestId() )
                                 .containsExactly( "app.log req2", "app.log req1", OLD + " req4" ) ;
        assertThat( logs.search( "demo", "backup", null, "WARN" ).found() ).hasSize( 2 ) ;
        assertThat( logs.search( "demo", "at place", "app.log", null ).found() ).hasSize( 1 ) ;
        assertThat( logs.search( "demo", ".*", null, null ).found() ).isEmpty() ;

        StringBuilder many = new StringBuilder() ;
        for( int i = 0; i < 501; i++ ) many.append( entry( i, "INFO", "backup" ) ) ;
        append( many.toString() ) ;
        SearchResult most = logs.search( "demo", "backup", null, null ) ;
        assertThat( most.found() ).hasSize( 500 ) ;
        assertThat( most.hasMore() ).isTrue() ;
        assertThat( most.found().getFirst().entry().requestId() ).isEqualTo( "req500" ) ;
    }

    @Test
    void unpacksOldFiles() throws IOException {
        pack( OLD, entry( 1, "INFO", "Old" ) ) ;
        assertThat( logs.readBefore( "demo", OLD, null, null ).entries() ).hasSize( 1 ) ;
        try( var in = logs.download( "demo", OLD ) ) {
            assertThat( new String( in.readAllBytes() ) ).isEqualTo( entry( 1, "INFO", "Old" ) ) ;
        }
    }

    @Test
    void cleaningKeepsTheFilesInUse() throws IOException {
        append( entry( 1, "INFO", "One" ) ) ;
        Files.writeString( folder.resolve( "launchd.log" ), "x" ) ;
        pack( OLD, "x" ) ;
        assertThat( logs.getFiles( "demo" ) ).extracting( LogFile::name ).containsExactly( "app.log", "launchd.log", OLD ) ;
        logs.clean( "demo" ) ;
        assertThat( logs.getFiles( "demo" ) ).extracting( f -> f.name() + f.size() ).containsExactly( "app.log0", "launchd.log0" ) ;
        verify( audit ).record( "LOGS_CLEANED", "demo", null ) ;
        assertThat( logs.readBefore( "demo", "app.log", null, null ).entries() ).isEmpty() ;
    }

    @Test
    void staysInTheFolder() throws IOException {
        append( "x\n" ) ;
        Path secret = Files.writeString( home.resolve( "secret" ), "s" ) ;
        Files.createSymbolicLink( folder.resolve( "link.log" ), secret ) ;
        Files.createDirectories( folder.resolve( "sub" ) ) ;
        for( String name : new String[]{ "../../secret", secret.toString(), "link.log", "sub", ".", "..", "", "APP.LOG" } ) {
            assertThatThrownBy( () -> logs.readBefore( "demo", name, null, null ) ).isInstanceOf( NotFoundException.class ) ;
            assertThatThrownBy( () -> logs.download( "demo", name ) ).isInstanceOf( NotFoundException.class ) ;
        }
        for( String id : new String[]{ "..", "other", "demo/../demo", "" } ) {
            assertThatThrownBy( () -> logs.getFiles( id ) ).isInstanceOf( NotFoundException.class ) ;
            assertThatThrownBy( () -> logs.clean( id ) ).isInstanceOf( NotFoundException.class ) ;
        }
        assertThatThrownBy( () -> logs.readBefore( "demo", "app.log", null, "x" ) ).isInstanceOf( InvalidRequestException.class ) ;
        assertThat( secret ).hasContent( "s" ) ;
    }
}
