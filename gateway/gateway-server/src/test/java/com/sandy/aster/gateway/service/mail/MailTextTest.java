package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.gateway.service.mail.MailDraft.MailFile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MailTextTest {

    @Test
    void textIsMadeFromHtml() {
        assertThat( MailText.fromHtml( """
                <html><head><style>p { color: red }</style></head><body>
                <h1>Tom &amp; Ann</h1><p>One<br>two</p>
                <table><tr><td>A</td><td>1</td></tr><tr><td>B</td><td>2</td></tr></table>
                <script>evil()</script></body></html>""" ) ).isEqualTo( "Tom & Ann\nOne\ntwo\nA  1\nB  2" ) ;
    }

    @Test
    void theLinkComesLast() {
        assertThat( MailText.addLinkToHtml( "<body>x</body>", "https://a/?b=1&c" ) )
                .startsWith( "<body>x<p" ).contains( "href=\"https://a/?b=1&amp;c\"" ).endsWith( "</body>" ) ;
    }

    @Test
    void whatIsNotValidIsRefused() {
        MailFile png = new MailFile( "a.png", new byte[ 1 ] ) ;
        assertThat( draft( "a\r\nBcc: x@example.com", "<img src=\"cid:a.png\">", png ).subject() ).isEqualTo( "a Bcc: x@example.com" ) ;
        assertThatThrownBy( () -> draft( "a", "<img src='cid:b.png'>", png ) ).isInstanceOf( InvalidRequestException.class ) ;
        assertThatThrownBy( () -> draft( " ", "x", png ) ).isInstanceOf( InvalidRequestException.class ) ;
        assertThatThrownBy( () -> draft( "a", " ", png ) ).isInstanceOf( InvalidRequestException.class ) ;
        assertThatThrownBy( () -> draft( "a", "x", new MailFile( "../a.png", new byte[ 1 ] ) ) ).isInstanceOf( InvalidRequestException.class ) ;
    }

    private MailDraft draft( String subject, String html, MailFile image ) {
        return new MailDraft( null, subject, null, html, List.of( image ), List.of(), null ) ;
    }
}
