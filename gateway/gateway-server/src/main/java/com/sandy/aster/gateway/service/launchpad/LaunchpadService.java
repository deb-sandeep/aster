package com.sandy.aster.gateway.service.launchpad;

import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.gateway.dao.launchpad.ExternalLink;
import com.sandy.aster.gateway.dao.launchpad.LaunchpadSetting;
import com.sandy.aster.gateway.dao.launchpad.repo.LaunchpadSettingRepo;
import com.sandy.aster.gateway.service.access.Access;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.control.AppState;
import com.sandy.aster.gateway.service.control.AppSupervisor;
import com.sandy.aster.gateway.service.launchpad.Launchpad.Entry;
import com.sandy.aster.gateway.service.launchpad.Launchpad.Section;
import com.sandy.aster.gateway.service.launchpad.Launchpad.Tile;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.registry.HostedApp;
import com.sandy.aster.gateway.service.session.GatewayUser;
import com.sandy.aster.gateway.service.session.UserRoles;
import com.sandy.aster.gateway.service.status.HealthChecker;
import com.sandy.aster.gateway.service.status.JobStatusReader;
import com.sandy.aster.gateway.service.status.Problem;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Stream;

/** Puts the tiles of applications and the external links together, in the order an admin has chosen. */
@Service
@RequiredArgsConstructor
public class LaunchpadService {

    private static final String PLATFORM = "Aster Platform" ;
    // Applications that serve others, such as the AI hub, are there too
    private static final String SERVICES = "Aster Services" ;
    private static final String FOR_ADMINS = Access.ROLE + UserRoles.ADMIN ;

    // The pages of app-admin, as in its menu
    private static final Map<String, List<Tile>> OWN_TILES = Map.of(
            PLATFORM, List.of( ownTile( "apps", "Applications", "hdd-stack" ),
                               ownTile( "launchpad", "Launchpad", "grid" ),
                               ownTile( "users", "Users", "people" ),
                               ownTile( "history", "History", "clock-history" ),
                               ownTile( "docs", "Docs", "book" ) ),
            SERVICES, List.of( ownTile( "mail", "Mail", "envelope" ) ) ) ;

    // Leads to the page that shows hidden tiles again
    private static final String ALWAYS_SHOWN = "tile:gateway/admin/launchpad" ;

    // So that a rollback doesn't lose what was decided about a new tile
    private static final Duration KEEP_UNSEEN = Duration.ofDays( 90 ) ;

    /**
     * @param key    Of a section, entry or tile
     * @param column For a section. Null to leave it where it is.
     */
    public record Arrangement( String key, boolean hidden, Integer column ) {}

    private final AppRegistry registry ;
    private final UserRoles userRoles ;
    private final AppSupervisor supervisor ;
    private final HealthChecker health ;
    private final JobStatusReader jobs ;
    private final LinkService links ;
    private final LaunchpadSettingRepo settingRepo ;
    private final AuditService audit ;

    // ---------------- Showing ------------------------------------------------

    /**
     * What a user may open and isn't hidden.
     *
     * @param user Null for a guest
     */
    public Launchpad get( GatewayUser user ) {
        Map<String, Set<String>> roles = new HashMap<>() ;
        Function<Tile, Boolean> isShown = t -> !t.isHidden() && t.access().stream().allMatch( a -> Access.allows(
                a, user == null ? null : roles.computeIfAbsent( t.appId(), id -> userRoles.rolesIn( id, user ) ) ) ) ;

        List<Section> sections = new ArrayList<>() ;
        for( Section s : getAll().sections() ) {
            if( s.isHidden() ) continue ;
            List<Entry> entries = s.entries().stream().filter( e -> !e.isHidden() )
                    .map( e -> new Entry( e.key(), e.name(), false, e.problem(),
                                          e.tiles().stream().filter( isShown::apply ).toList() ) )
                    .filter( e -> !e.tiles().isEmpty() ).toList() ;
            if( !entries.isEmpty() ) sections.add( new Section( s.key(), s.name(), false, s.column(), entries ) ) ;
        }
        return new Launchpad( sections ) ;
    }

    /** Everything, for admins. */
    public Launchpad getAll() {
        Map<String, LaunchpadSetting> settings = new HashMap<>() ;
        settingRepo.findAll().forEach( s -> settings.put( s.getItemKey(), s ) ) ;

        Map<String, List<Entry>> sections = new TreeMap<>( String.CASE_INSENSITIVE_ORDER ) ;
        for( HostedApp app : registry.all() ) {
            List<Tile> tiles = tilesOf( app, settings ) ;
            if( tiles.isEmpty() ) continue ;
            List<Entry> entries = sections.computeIfAbsent( app.manifest().section(), n -> new ArrayList<>() ) ;
            if( tiles.size() == 1 ) {
                entries.add( alone( tiles.getFirst() ) ) ;
            }
            else {
                String key = "app:" + app.id() ;
                entries.add( group( key, app.manifest().name(), tiles, settings ) ) ;
            }
        }
        addLinks( sections, settings ) ;
        OWN_TILES.forEach( ( section, tiles ) -> tiles.forEach( t ->
                sections.computeIfAbsent( section, n -> new ArrayList<>() ).add( alone( withSetting( t, settings ) ) ) ) ) ;

        List<Section> all = sections.entrySet().stream().map( e -> {
            String key = "section:" + e.getKey() ;
            return new Section( key, e.getKey(), isHidden( settings, key ), columnOf( settings, key ),
                                sorted( e.getValue(), Entry::key, this::nameOf, settings ) ) ;
        } ).toList() ;
        return new Launchpad( sorted( all, Section::key, Section::name, settings ).stream()
                                      .sorted( Comparator.comparingInt( Section::column ) ).toList() ) ;
    }

    private void addLinks( Map<String, List<Entry>> sections, Map<String, LaunchpadSetting> settings ) {
        Map<String, Map<String, List<Tile>>> groups = new TreeMap<>( String.CASE_INSENSITIVE_ORDER ) ;
        for( ExternalLink link : links.getAll() ) {
            Tile tile = toTile( link, settings ) ;
            if( link.getGroupName() == null ) {
                sections.computeIfAbsent( link.getSection(), n -> new ArrayList<>() ).add( alone( tile ) ) ;
            }
            else {
                groups.computeIfAbsent( link.getSection(), n -> new TreeMap<>( String.CASE_INSENSITIVE_ORDER ) )
                      .computeIfAbsent( link.getGroupName(), n -> new ArrayList<>() ).add( tile ) ;
            }
        }
        groups.forEach( ( section, byName ) -> byName.forEach( ( name, tiles ) ->
                sections.computeIfAbsent( section, n -> new ArrayList<>() )
                        .add( group( "group:" + section + "/" + name, name, tiles, settings ) ) ) ) ;
    }

    private Entry group( String key, String name, List<Tile> tiles, Map<String, LaunchpadSetting> settings ) {
        Problem first = tiles.getFirst().problem() ;
        boolean isShared = tiles.stream().allMatch( t -> t.problem() == first ) ;
        return new Entry( key, name, isHidden( settings, key ), isShared ? first : null,
                          sorted( tiles, Tile::key, Tile::name, settings ) ) ;
    }

    private List<Tile> tilesOf( HostedApp app, Map<String, LaunchpadSetting> settings ) {
        Manifest m = app.manifest() ;
        Problem problem = findProblem( app ) ;
        String root = "/apps/" + app.id() + "/" ;
        List<Tile> tiles = new ArrayList<>() ;
        for( Manifest.Spa s : m.spas() ) {
            if( !s.tile() ) continue ;
            String key = "tile:" + app.id() + "/" + s.id() + "/" ;
            tiles.add( new Tile( key, app.id(), s.name(), isHidden( settings, key ), s.icon(), s.color(),
                                 root + s.id() + "/", false, List.of( s.access() ), problem ) ) ;
        }
        for( Manifest.Tile t : m.tiles() ) {
            String key = "tile:" + app.id() + "/" + t.spa() + t.path() ;
            String spaAccess = app.spa( t.spa() ).orElseThrow().access() ;
            tiles.add( new Tile( key, app.id(), t.name(), isHidden( settings, key ), t.icon(), t.color(),
                                 root + t.spa() + t.path(), false,
                                 t.access() == null ? List.of( spaAccess ) : List.of( spaAccess, t.access() ), problem ) ) ;
        }
        return tiles ;
    }

    private static Tile ownTile( String page, String name, String icon ) {
        return new Tile( "tile:gateway/admin/" + page, UserRoles.GATEWAY, name, false, icon, "#e4d9fa",
                         "/admin/" + page, false, List.of( FOR_ADMINS ), null ) ;
    }

    private Tile withSetting( Tile t, Map<String, LaunchpadSetting> settings ) {
        return new Tile( t.key(), t.appId(), t.name(), isHidden( settings, t.key() ), t.icon(), t.color(), t.url(),
                         t.isExternal(), t.access(), t.problem() ) ;
    }

    private Tile toTile( ExternalLink l, Map<String, LaunchpadSetting> settings ) {
        String key = "link:" + l.getId() ;
        return new Tile( key, UserRoles.GATEWAY, l.getName(), isHidden( settings, key ), l.getIcon(), l.getColor(), l.getUrl(),
                         true, List.of( l.getAccess() ), links.isDown( l ) ? Problem.DOWN : null ) ;
    }

    // Hidden or not is the same thing for the entry and its only tile
    private Entry alone( Tile t ) {
        return new Entry( t.key(), null, t.isHidden(), null, List.of( t ) ) ;
    }

    private String nameOf( Entry e ) {
        return e.name() != null ? e.name() : e.tiles().getFirst().name() ;
    }

    private Problem findProblem( HostedApp app ) {
        AppState state = supervisor.last( app.id() ).map( s -> s.state() ).orElse( null ) ;
        boolean isDown = health.last( app.id() ).map( c -> !c.isOk() ).orElse( false ) ;
        if( state == AppState.STOPPED || state == AppState.STOPPING ) return Problem.STOPPED ;
        if( state == AppState.STARTING && isDown ) return Problem.STARTING ;
        return isDown ? Problem.DOWN : jobs.findProblem( app.id() ).orElse( null ) ;
    }

    private boolean isHidden( Map<String, LaunchpadSetting> settings, String key ) {
        return settings.containsKey( key ) && settings.get( key ).isHidden() ;
    }

    private int columnOf( Map<String, LaunchpadSetting> settings, String key ) {
        return settings.containsKey( key ) ? settings.get( key ).getColumnNo() : 1 ;
    }

    // What is new comes at the end, by name
    private <T> List<T> sorted( List<T> items, Function<T, String> key, Function<T, String> name,
                                Map<String, LaunchpadSetting> settings ) {
        return items.stream().sorted( Comparator.comparingInt( ( T t ) -> {
            LaunchpadSetting s = settings.get( key.apply( t ) ) ;
            return s == null ? Integer.MAX_VALUE : s.getSortOrder() ;
        } ).thenComparing( name, String.CASE_INSENSITIVE_ORDER ) ).toList() ;
    }

    // ---------------- Arranging ----------------------------------------------

    /** @param wanted Every item, in the wanted order. Only the order among neighbours counts. */
    @Transactional
    public void arrange( List<Arrangement> wanted ) {
        Set<String> known = new HashSet<>( keys().toList() ) ;
        Map<String, LaunchpadSetting> settings = new HashMap<>() ;
        settingRepo.findAll().forEach( s -> settings.put( s.getItemKey(), s ) ) ;
        Set<String> done = new HashSet<>() ;
        for( int i = 0; i < wanted.size(); i++ ) {
            Arrangement a = wanted.get( i ) ;
            if( !known.contains( a.key() ) || !done.add( a.key() ) ) {
                throw new InvalidRequestException( "The launchpad has changed meanwhile. Load it again." ) ;
            }
            if( a.hidden() && a.key().equals( ALWAYS_SHOWN ) ) {
                throw new InvalidRequestException( "The Launchpad tile can't be hidden" ) ;
            }
            if( a.column() != null && a.column() != 1 && a.column() != 2 ) {
                throw new InvalidRequestException( "The column must be 1 or 2" ) ;
            }
            LaunchpadSetting s = settings.computeIfAbsent( a.key(), k -> new LaunchpadSetting() ) ;
            s.setItemKey( a.key() ) ;
            s.setHidden( a.hidden() ) ;
            s.setSortOrder( i ) ;
            if( a.column() != null ) s.setColumnNo( a.column() ) ;
            s.setLastSeenAt( Instant.now() ) ;
            settingRepo.save( s ) ;
        }
        audit.record( "LAUNCHPAD_CHANGED", null, null ) ;
    }

    private Stream<String> keys() {
        return getAll().sections().stream().flatMap( s -> Stream.concat( Stream.of( s.key() ),
                s.entries().stream().flatMap( e -> Stream.concat( Stream.of( e.key() ), e.tiles().stream().map( Tile::key ) ) ) ) )
                .distinct() ;
    }

    @Scheduled( fixedDelay = 6 * 3600_000, initialDelay = 120_000 )
    public void forgetUnseen() {
        Instant now = Instant.now() ;
        Set<String> known = new HashSet<>( keys().toList() ) ;
        for( LaunchpadSetting s : settingRepo.findAll() ) {
            if( known.contains( s.getItemKey() ) ) {
                s.setLastSeenAt( now ) ;
                settingRepo.save( s ) ;
            }
            else if( s.getLastSeenAt().plus( KEEP_UNSEEN ).isBefore( now ) ) {
                settingRepo.deleteById( s.getId() ) ;
            }
        }
    }
}
