package com.sandy.aster.gateway.service.session;

import java.util.LinkedHashMap;
import java.util.Map;

/** Makes "Chrome on Mac" out of a User-Agent header. Only a help for people. */
public final class DeviceName {

    // The first match counts: Chrome also calls itself Safari, and Android Linux
    private static final Map<String, String> BROWSERS = new LinkedHashMap<>() ;
    private static final Map<String, String> SYSTEMS = new LinkedHashMap<>() ;

    static {
        BROWSERS.put( "Edg", "Edge" ) ;
        BROWSERS.put( "OPR/", "Opera" ) ;
        BROWSERS.put( "SamsungBrowser/", "Samsung Internet" ) ;
        BROWSERS.put( "Firefox/", "Firefox" ) ;
        BROWSERS.put( "FxiOS/", "Firefox" ) ;
        BROWSERS.put( "CriOS/", "Chrome" ) ;
        BROWSERS.put( "Chrome/", "Chrome" ) ;
        BROWSERS.put( "Safari/", "Safari" ) ;

        SYSTEMS.put( "iPhone", "iPhone" ) ;
        SYSTEMS.put( "iPad", "iPad" ) ;
        SYSTEMS.put( "Android", "Android" ) ;
        SYSTEMS.put( "Macintosh", "Mac" ) ;
        SYSTEMS.put( "Windows", "Windows" ) ;
        SYSTEMS.put( "Linux", "Linux" ) ;
    }

    private DeviceName() {}

    public static String of( String userAgent ) {
        String browser = find( BROWSERS, userAgent ) ;
        String system = find( SYSTEMS, userAgent ) ;
        if( browser != null && system != null ) return browser + " on " + system ;
        return userAgent.isBlank() ? "Unknown device" : userAgent ;
    }

    private static String find( Map<String, String> names, String userAgent ) {
        return names.entrySet().stream().filter( e -> userAgent.contains( e.getKey() ) )
                    .map( Map.Entry::getValue ).findFirst().orElse( null ) ;
    }
}
