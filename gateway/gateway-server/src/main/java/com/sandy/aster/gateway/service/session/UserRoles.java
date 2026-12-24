package com.sandy.aster.gateway.service.session;

import com.sandy.aster.gateway.service.registry.AppRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserRoles {

    public static final String GATEWAY = "gateway" ;
    public static final String ADMIN = "admin" ;

    private final AppRegistry registry ;

    /** The user's roles in one application. Empty if there is no such application. */
    public Set<String> rolesIn( String appId, GatewayUser user ) {
        if( !user.isAdmin() ) return Set.of() ;
        if( appId.equals( GATEWAY ) ) return Set.of( ADMIN ) ;
        return registry.find( appId ).map( a -> Set.copyOf( a.manifest().roles() ) ).orElse( Set.of() ) ;
    }
}
