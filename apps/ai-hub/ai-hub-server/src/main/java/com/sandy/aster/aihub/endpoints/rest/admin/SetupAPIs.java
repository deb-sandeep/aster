package com.sandy.aster.aihub.endpoints.rest.admin;

import com.sandy.aster.aihub.dao.AppDao.KeyRow;
import com.sandy.aster.aihub.dao.EventDao.EventChoices;
import com.sandy.aster.aihub.dao.EventDao.EventFilter;
import com.sandy.aster.aihub.dao.EventDao.EventRow;
import com.sandy.aster.aihub.dao.Found;
import com.sandy.aster.aihub.dao.SetupDao;
import com.sandy.aster.aihub.dao.SetupDao.VersionRow;
import com.sandy.aster.aihub.service.EventLog;
import com.sandy.aster.aihub.service.provider.ModelClient;
import com.sandy.aster.aihub.service.setup.AppSetup;
import com.sandy.aster.aihub.service.setup.Bounds;
import com.sandy.aster.aihub.service.setup.CentralSetup;
import com.sandy.aster.aihub.service.setup.CentralSetup.Gateway;
import com.sandy.aster.aihub.service.setup.KeyService;
import com.sandy.aster.aihub.service.setup.SetupService;
import com.sandy.aster.aihub.service.setup.SetupService.Saved;
import com.sandy.aster.aihub.service.setup.SetupSet;
import com.sandy.aster.aihub.service.setup.SetupSet.App;
import com.sandy.aster.aihub.service.setup.Tier;
import com.sandy.aster.aihub.service.usage.UsageService;
import com.sandy.aster.aihub.service.usage.UsageService.Budget;
import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Both levels of the configuration. */
@RestController
@RequiredArgsConstructor
@RequestMapping( "/Setup" )
public class SetupAPIs {

    private static final int MAX_ROWS = 500 ;

    public record CentralVO( Long version, CentralSetup setup, List<String> gatewaysWithKey, Map<String, Tier> tiers ) {}

    /** @param base The version that the change was made from. Null for the first */
    public record SaveReq( Long base, JsonNode setup, String note, Boolean force ) {}

    public record GatewayKeyReq( String gateway, String key ) {}

    /** @param problem Null if it answered */
    public record GatewayTestVO( String problem, List<String> models ) {}

    public record AppVO( long id, String name, boolean enabled, Bounds bounds, Long version, AppSetup setup, List<String> problems, Budget budget ) {}

    public record NewAppReq( String name, Bounds bounds ) {}

    public record AppReq( boolean enabled, Bounds bounds ) {}

    private final SetupService setup ;
    private final KeyService keys ;
    private final UsageService usage ;
    private final ModelClient client ;
    private final EventLog events ;
    private final ObjectMapper mapper ;

    @GetMapping( "/Central" )
    public ResponseEntity<AR<CentralVO>> central() {
        SetupSet set = setup.current() ;
        CentralSetup c = set.getCentral() ;
        return AR.success( new CentralVO( set.getCentralVersion(), c, c.gateways().keySet().stream().filter( set::hasKey ).toList(),
                                          c.models().keySet().stream().collect( Collectors.toMap( m -> m, c::tierOf ) ) ) ) ;
    }

    @PutMapping( "/Central" )
    public ResponseEntity<AR<Saved>> saveCentral( @RequestBody SaveReq req ) {
        return AR.success( setup.saveCentral( req.base(), mapper.writeValueAsString( req.setup() ), req.note(), Boolean.TRUE.equals( req.force() ) ) ) ;
    }

    @PutMapping( "/GatewayKey" )
    public ResponseEntity<AR<String>> saveGatewayKey( @RequestBody GatewayKeyReq req ) {
        setup.saveGatewayKey( req.gateway(), req.key() ) ;
        return AR.success() ;
    }

    @PostMapping( "/GatewayTest" )
    public ResponseEntity<AR<GatewayTestVO>> testGateway( @RequestParam String gateway ) throws InterruptedException {
        SetupSet set = setup.current() ;
        Gateway g = set.getCentral().gateways().get( gateway ) ;
        if( g == null ) throw new NotFoundException( "There is no such gateway" ) ;
        try {
            return AR.success( new GatewayTestVO( null, client.models( g, set.keyOf( gateway ) ) ) ) ;
        }
        catch( IOException e ) {
            return AR.success( new GatewayTestVO( e.getMessage() == null ? "It can't be reached" : e.getMessage(), List.of() ) ) ;
        }
    }

    @GetMapping( "/Central/Versions" )
    public ResponseEntity<AR<List<VersionRow>>> centralVersions() { return AR.success( setup.versions( SetupDao.CENTRAL ) ) ; }

    @GetMapping( "/Version/{id}" )
    public ResponseEntity<AR<VersionRow>> version( @PathVariable long id ) { return AR.success( setup.version( id ) ) ; }

    @GetMapping( "/App" )
    public ResponseEntity<AR<List<AppVO>>> apps() {
        return AR.success( setup.current().getApps().values().stream().map( this::view )
                                .sorted( Comparator.comparing( AppVO::name, String.CASE_INSENSITIVE_ORDER ) ).toList() ) ;
    }

    @GetMapping( "/App/{id}" )
    public ResponseEntity<AR<AppVO>> app( @PathVariable long id ) { return AR.success( view( setup.app( id ) ) ) ; }

    @PostMapping( "/App" )
    public ResponseEntity<AR<Long>> addApp( @RequestBody NewAppReq req ) { return AR.success( setup.addApp( req.name(), req.bounds() ) ) ; }

    @PutMapping( "/App/{id}" )
    public ResponseEntity<AR<List<String>>> changeApp( @PathVariable long id, @RequestBody AppReq req ) {
        return AR.success( setup.changeApp( id, req.enabled(), req.bounds() ) ) ;
    }

    @PutMapping( "/App/{id}/Routing" )
    public ResponseEntity<AR<Saved>> saveRouting( @PathVariable long id, @RequestBody SaveReq req ) {
        return AR.success( setup.saveApp( id, req.base(), mapper.writeValueAsString( req.setup() ), req.note() ) ) ;
    }

    @GetMapping( "/App/{id}/Versions" )
    public ResponseEntity<AR<List<VersionRow>>> appVersions( @PathVariable long id ) { return AR.success( setup.versions( setup.app( id ).id() ) ) ; }

    @GetMapping( "/App/{id}/Key" )
    public ResponseEntity<AR<List<KeyRow>>> keys( @PathVariable long id ) { return AR.success( keys.keysOf( id ) ) ; }

    @PostMapping( "/App/{id}/Key" )
    public ResponseEntity<AR<String>> addKey( @PathVariable long id ) { return AR.success( keys.create( id ) ) ; }

    @DeleteMapping( "/App/{id}/Key/{keyId}" )
    public ResponseEntity<AR<String>> revokeKey( @PathVariable long id, @PathVariable long keyId ) {
        keys.revoke( id, keyId ) ;
        return AR.success() ;
    }

    @GetMapping( "/Event" )
    public ResponseEntity<AR<Found<EventRow>>> events( EventFilter filter, @RequestParam( defaultValue = "0" ) int offset,
                                                       @RequestParam( defaultValue = "50" ) int count ) {
        return AR.success( events.find( filter, Math.max( offset, 0 ), Math.clamp( count, 1, MAX_ROWS ) ) ) ;
    }

    @GetMapping( "/Event/Choices" )
    public ResponseEntity<AR<EventChoices>> eventChoices() { return AR.success( events.choices() ) ; }

    /** Needs ids or maxId, so that a call without a filter doesn't delete everything. */
    @DeleteMapping( "/Event" )
    public ResponseEntity<AR<Integer>> deleteEvents( EventFilter filter ) { return AR.success( events.delete( filter ) ) ; }

    private AppVO view( App a ) {
        return new AppVO( a.id(), a.name(), a.enabled(), a.bounds(), a.setupVersion(), a.setup(), setup.problemsOf( a ), usage.budget( a ) ) ;
    }
}
