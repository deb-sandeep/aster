package com.sandy.aster.core.alert;

/**
 * Something that needs attention.
 *
 * @param key    Names the problem within the application: the same key again
 *               is one more occurrence, not another alert
 * @param title  One line. It is also mailed, so don't put anything private in it
 * @param detail Null if the title says it all
 * @param link   A page of the application that helps, as 'spa/path'. Can be null
 * @param role   Those with this role in the application see it too. Null for admins only
 */
public record Alert( String key, Severity severity, String title, String detail, String link, String role ) {

    private static final String KEY = "[A-Za-z0-9][A-Za-z0-9._/-]{0,99}" ;
    private static final String LINK = "[A-Za-z0-9][A-Za-z0-9._~/?=&%+-]{0,400}" ;

    public Alert {
        checkKey( key ) ;
        if( severity == null ) throw new IllegalArgumentException( "An alert needs a severity" ) ;
        if( title == null || title.isBlank() ) throw new IllegalArgumentException( "An alert needs a title" ) ;
        if( link != null && ( !link.matches( LINK ) || link.contains( ".." ) || link.contains( "//" ) ) ) {
            throw new IllegalArgumentException( "The link of an alert must be like 'spa/path', not '" + link + "'" ) ;
        }
    }

    public static Alert of( Severity severity, String key, String title ) {
        return new Alert( key, severity, title, null, null, null ) ;
    }

    public Alert withDetail( String detail ) { return new Alert( key, severity, title, detail, link, role ) ; }
    public Alert withLink( String link )     { return new Alert( key, severity, title, detail, link, role ) ; }
    public Alert withRole( String role )     { return new Alert( key, severity, title, detail, link, role ) ; }

    public static void checkKey( String key ) {
        if( key == null || !key.matches( KEY ) ) {
            throw new IllegalArgumentException( "'" + key + "' can't be the key of an alert" ) ;
        }
    }
}
