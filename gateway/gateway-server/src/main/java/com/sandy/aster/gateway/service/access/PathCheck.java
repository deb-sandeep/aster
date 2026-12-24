package com.sandy.aster.gateway.service.access;

import java.util.regex.Pattern;

/**
 * Refuses paths that an application could read differently from the access
 * rules. Browsers never send them for a normal link.
 */
public final class PathCheck {

    // '//', ';' and '\', and the encoded forms of '/', '\', ';' and a zero byte
    private static final Pattern ODD =
            Pattern.compile( "//|[;\\\\]|%(2f|5c|3b|00)", Pattern.CASE_INSENSITIVE ) ;

    // A segment that is '.' or '..', with either dot possibly encoded
    private static final Pattern DOTS =
            Pattern.compile( "/(\\.|%2e){1,2}(/|$)", Pattern.CASE_INSENSITIVE ) ;

    private PathCheck() {}

    /** @param path As sent by the browser, not decoded */
    public static boolean isPlain( String path ) {
        return path.startsWith( "/" ) && !ODD.matcher( path ).find() && !DOTS.matcher( path ).find() ;
    }
}
