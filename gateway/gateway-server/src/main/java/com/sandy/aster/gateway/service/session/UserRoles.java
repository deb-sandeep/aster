package com.sandy.aster.gateway.service.session;

import com.sandy.aster.gateway.service.registry.AppRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserRoles {

    public static final String GATEWAY = "gateway" ;
    public static final String ADMIN = "admin" ;

    private final AppRegistry registry ;

    /** The user's roles in one application. Empty if there is no such application. */
    public Set<String> rolesIn( String appId, GatewayUser user ) {
        if( appId.equals( GATEWAY ) ) return user.isAdmin() ? Set.of( ADMIN ) : Set.of() ;

        Set<String> declared = registry.find( appId )
                .map( a -> Set.copyOf( a.manifest().roles() ) ).orElse( Set.of() ) ;
        if( user.isAdmin() ) return declared ;

        // A role that the application has dropped means nothing any more
        Set<String> held = new HashSet<>( user.roles().getOrDefault( appId, Set.of() ) ) ;
        held.retainAll( declared ) ;
        return held ;
    }
}
