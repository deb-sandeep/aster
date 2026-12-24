package com.sandy.aster.gateway.service.access;

import java.util.Set;

/** The access values of app.json: open, login or role:&lt;name&gt;. */
public final class Access {

    public static final String OPEN = "open" ;
    public static final String LOGIN = "login" ;
    public static final String ROLE = "role:" ;

    private Access() {}

    /** @param roles The user's roles in the application. Null for a guest. */
    public static boolean allows( String access, Set<String> roles ) {
        if( access.equals( OPEN ) ) return true ;
        if( roles == null ) return false ;
        return access.equals( LOGIN ) || roles.contains( access.substring( ROLE.length() ) ) ;
    }
}
