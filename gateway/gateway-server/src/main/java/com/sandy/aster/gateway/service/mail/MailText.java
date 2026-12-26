package com.sandy.aster.gateway.service.mail;

import org.springframework.web.util.HtmlUtils;

/** Text from HTML, for mail programs that show no HTML, and the link below a mail. */
final class MailText {

    private MailText() {}

    static String fromHtml( String html ) {
        String s = html.replaceAll( "(?is)<(head|style|script|title)\\b.*?</\\1\\s*>", "" )
                       .replaceAll( "(?s)<!--.*?-->", "" )
                       .replaceAll( "\\s+", " " )
                       .replaceAll( "(?i)<br\\s*/?>|</(p|div|tr|h[1-6]|li|table|ul|ol)\\s*>", "\n" )
                       .replaceAll( "(?i)<li\\b[^>]*>", "- " )
                       .replaceAll( "(?i)</(td|th)\\s*>", "  " )
                       .replaceAll( "<[^>]*>", "" ) ;
        return HtmlUtils.htmlUnescape( s ).replaceAll( "[ \\t\\u00a0]+\\n", "\n" ).replaceAll( "\\n[ \\t]+", "\n" )
                        .replaceAll( "\\n{3,}", "\n\n" ).strip() ;
    }

    static String addLink( String text, String url ) {
        return text + "\n\n" + url + "\n" ;
    }

    static String addLinkToHtml( String html, String url ) {
        String safe = HtmlUtils.htmlEscape( url ) ;
        String link = "<p style=\"margin-top:24px\"><a href=\"" + safe + "\">Open in Aster</a></p>" ;
        int end = html.toLowerCase().lastIndexOf( "</body" ) ;
        return end < 0 ? html + link : html.substring( 0, end ) + link + html.substring( end ) ;
    }
}
