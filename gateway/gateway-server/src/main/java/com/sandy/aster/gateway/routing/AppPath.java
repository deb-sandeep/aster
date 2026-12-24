package com.sandy.aster.gateway.routing;

/**
 * An address under /api/&lt;id&gt; or /apps/&lt;id&gt;, taken apart.
 *
 * @param rest What follows the ID, still encoded. Empty or starts with '/'.
 */
record AppPath( String appId, String rest ) {

    static final String API = "/api/" ;
    static final String FILES = "/apps/" ;

    /** Null if the path doesn't start with the root. */
    static AppPath parse( String path, String root ) {
        if( !path.startsWith( root ) ) return null ;
        int end = path.indexOf( '/', root.length() ) ;
        return end < 0 ? new AppPath( path.substring( root.length() ), "" )
                       : new AppPath( path.substring( root.length(), end ), path.substring( end ) ) ;
    }
}
