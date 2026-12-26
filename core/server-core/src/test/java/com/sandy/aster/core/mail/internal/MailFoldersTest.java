package com.sandy.aster.core.mail.internal;

import com.sandy.aster.core.mail.Mail;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MailFoldersTest {

    private static final byte[] BYTES = { 1, 2, 3 } ;

    @TempDir Path home ;
    private final ObjectMapper mapper = new ObjectMapper() ;

    @Test
    void aMailIsAFolderWithItsFiles() throws Exception {
        Path root = home.resolve( "mail/x" ) ;
        new MailFolders( root, mapper ).send( Mail.of( "report/2027-01", "Report" ).withHtml( "<b>Hi</b>" )
                .withImage( "chart.png", BYTES ).withAttachment( "Report 1.pdf", BYTES ).withLink( "board/reports" ) ) ;

        List<Path> mails ;
        try( var all = Files.list( root ) ) { mails = all.toList() ; }
        assertThat( mails ).hasSize( 1 ) ;
        assertThat( mails.getFirst().toString() ).endsWith( ".mail" ) ;
        assertThat( mails.getFirst().resolve( "chart.png" ) ).hasBinaryContent( BYTES ) ;
        assertThat( mails.getFirst().resolve( "Report 1.pdf" ) ).hasBinaryContent( BYTES ) ;
        JsonNode json = mapper.readTree( Files.readString( mails.getFirst().resolve( "mail.json" ) ) ) ;
        assertThat( List.of( "id", "subject", "html", "link" ).stream().map( f -> json.path( f ).asString() ) )
                .containsExactly( "report/2027-01", "Report", "<b>Hi</b>", "board/reports" ) ;
        assertThat( json.at( "/inline/0" ).asString() ).isEqualTo( "chart.png" ) ;
        assertThat( json.at( "/attachments/0" ).asString() ).isEqualTo( "Report 1.pdf" ) ;
    }

    @Test
    void aMailThatCannotBeWrittenFails() throws Exception {
        MailFolders mails = new MailFolders( Files.writeString( home.resolve( "file" ), "" ).resolve( "x" ), mapper ) ;
        assertThatThrownBy( () -> mails.send( Mail.of( "a", "A" ).withText( "a" ) ) ).isInstanceOf( UncheckedIOException.class ) ;
        assertThatThrownBy( () -> mails.send( Mail.of( "a", "A" ) ) ).isInstanceOf( IllegalArgumentException.class ) ;
    }

    @ParameterizedTest
    @ValueSource( strings = { "", "../x", "a/b", ".hidden", "a\\b", "a\nb", "mail.json" } )
    void aFileStaysInTheFolderOfItsMail( String name ) {
        assertThatThrownBy( () -> Mail.of( "a", "A" ).withAttachment( name, BYTES ) )
                .isInstanceOf( IllegalArgumentException.class ) ;
    }
}
