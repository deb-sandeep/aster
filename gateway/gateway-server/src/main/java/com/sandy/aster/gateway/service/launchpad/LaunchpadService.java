package com.sandy.aster.gateway.service.launchpad;

import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.gateway.service.access.Access;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.registry.HostedApp;
import com.sandy.aster.gateway.service.session.GatewayUser;
import com.sandy.aster.gateway.service.session.UserRoles;
import com.sandy.aster.gateway.service.status.HealthChecker;
import com.sandy.aster.gateway.service.status.JobStatusReader;
import com.sandy.aster.gateway.service.status.Problem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class LaunchpadService {

    private static final String OWN_SECTION = "Aster" ;
    private static final Tile ADMIN = new Tile( UserRoles.GATEWAY, "Admin", "people", "#e4d9fa", "/admin/", null ) ;

    /** @param problem Null if there is none */
    public record Tile( String appId, String name, String icon, String color, String url, Problem problem ) {}

    private final AppRegistry registry ;
    private final UserRoles userRoles ;
    private final HealthChecker health ;
    private final JobStatusReader jobs ;

    /**
     * The SPAs that the user may open, by section.
     *
     * @param user Null for a guest
     */
    public Map<String, List<Tile>> getTiles( GatewayUser user ) {
        Map<String, List<Tile>> sections = new TreeMap<>( String.CASE_INSENSITIVE_ORDER ) ;
        for( HostedApp app : registry.all() ) {
            Set<String> roles = user == null ? null : userRoles.rolesIn( app.id(), user ) ;
            List<Manifest.Spa> spas = app.manifest().spas().stream()
                    .filter( s -> Access.allows( s.access(), roles ) ).toList() ;
            if( spas.isEmpty() ) continue ;

            Problem problem = findProblem( app.id() ) ;
            List<Tile> tiles = sections.computeIfAbsent( app.manifest().section(), s -> new ArrayList<>() ) ;
            spas.forEach( s -> tiles.add( new Tile( app.id(), s.name(), s.icon(), s.color(),
                                                   "/apps/" + app.id() + "/" + s.id() + "/", problem ) ) ) ;
        }
        if( user != null && user.isAdmin() ) {
            sections.computeIfAbsent( OWN_SECTION, s -> new ArrayList<>() ).add( ADMIN ) ;
        }
        sections.values().forEach( tiles -> tiles.sort(
                Comparator.comparing( Tile::name, String.CASE_INSENSITIVE_ORDER ) ) ) ;
        return sections ;
    }

    private Problem findProblem( String appId ) {
        return health.isDown( appId ) ? Problem.DOWN : jobs.findProblem( appId ).orElse( null ) ;
    }
}
