package com.sandy.aster.aihub.service.setup;

import com.sandy.aster.aihub.dao.AppDao;
import com.sandy.aster.aihub.dao.AppDao.AppRow;
import com.sandy.aster.aihub.dao.SetupDao;
import com.sandy.aster.aihub.dao.SetupDao.VersionRow;
import com.sandy.aster.aihub.service.EventLog;
import com.sandy.aster.aihub.service.setup.SetupSet.App;
import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/** Both levels of the configuration: what is in force, and how it is changed. */
@Service
public class SetupService {

    private static final String NAME = "[A-Za-z0-9][A-Za-z0-9 ._-]{0,63}" ;

    /** @param brokenApps What a central change did to the routing of applications */
    public record Saved( Long version, List<String> brokenApps ) {}

    private final AppDao apps ;
    private final SetupDao dao ;
    private final SecretBox secrets ;
    private final EventLog events ;
    private final TransactionTemplate tx ;
    private final Clock clock ;
    // A misspelt setting must not be ignored
    private final ObjectMapper strict = JsonMapper.builder().enable( DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES )
            .enable( DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES ).enable( EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS ).build() ;

    private final List<Runnable> listeners = new CopyOnWriteArrayList<>() ;
    private volatile SetupSet current ;

    public SetupService( AppDao apps, SetupDao dao, SecretBox secrets, EventLog events, TransactionTemplate tx, Clock clock ) {
        this.apps = apps ;
        this.dao = dao ;
        this.secrets = secrets ;
        this.events = events ;
        this.tx = tx ;
        this.clock = clock ;
        this.current = load() ;
    }

    public SetupSet current() { return current ; }

    public void onChange( Runnable listener ) { listeners.add( listener ) ; }

    /**
     * @param base  The version that the change was made from
     * @param force Also if it makes the routing of an application unusable
     */
    public synchronized Saved saveCentral( Long base, String content, String note, boolean force ) {
        checkBase( base, current.getCentralVersion() ) ;
        CentralSetup setup = parse( content, CentralSetup.class ) ;
        refuse( SetupChecker.check( setup ) ) ;
        List<String> broken = brokenBy( setup ) ;
        if( !broken.isEmpty() && !force ) throw new BrokenAppsException( broken ) ;
        dao.insert( SetupDao.CENTRAL, strict.writeValueAsString( setup ), events.userName(), clock.instant(), noteOf( note ) ) ;
        events.record( "SETUP_CHANGED", "Gateways and models", noteOf( note ) ) ;
        reload() ;
        return new Saved( current.getCentralVersion(), broken ) ;
    }

    public synchronized Saved saveApp( long appId, Long base, String content, String note ) {
        App app = app( appId ) ;
        checkBase( base, app.setupVersion() ) ;
        AppSetup setup = parse( content, AppSetup.class ) ;
        refuse( SetupChecker.check( setup, current.getCentral(), app.bounds() ) ) ;
        dao.insert( appId, strict.writeValueAsString( setup ), events.userName(), clock.instant(), noteOf( note ) ) ;
        events.record( "ROUTING_CHANGED", app.name(), noteOf( note ) ) ;
        reload() ;
        return new Saved( app( appId ).setupVersion(), List.of() ) ;
    }

    public synchronized long addApp( String name, Bounds bounds ) {
        String clean = name == null ? "" : name.strip() ;
        if( !clean.matches( NAME ) ) throw new InvalidRequestException( "A name has letters, digits, spaces, '.', '_' and '-'" ) ;
        if( current.getApps().values().stream().anyMatch( a -> a.name().equalsIgnoreCase( clean ) ) ) {
            throw new ConflictException( "There is an application with this name" ) ;
        }
        checkBounds( bounds ) ;
        AppSetup setup = FirstSetup.of( current.getCentral(), bounds ) ;
        refuse( SetupChecker.check( setup, current.getCentral(), bounds ) ) ;
        Long id = tx.execute( s -> {
            long appId = apps.insert( row( 0, clean, true, bounds ), clock.instant() ) ;
            dao.insert( appId, strict.writeValueAsString( setup ), events.userName(), clock.instant(), "Made with the application" ) ;
            return appId ;
        } ) ;
        events.record( "APPLICATION_ADDED", clean, null ) ;
        reload() ;
        return id ;
    }

    /** @return What is wrong with its routing now */
    public synchronized List<String> changeApp( long appId, boolean enabled, Bounds bounds ) {
        App app = app( appId ) ;
        checkBounds( bounds ) ;
        apps.update( row( appId, app.name(), enabled, bounds ) ) ;
        events.record( "APPLICATION_CHANGED", app.name(), ( enabled ? "on, " : "off, " ) + bounds ) ;
        reload() ;
        return SetupChecker.check( app.setup(), current.getCentral(), bounds ) ;
    }

    /** @param key Null to remove it */
    public synchronized void saveGatewayKey( String gateway, String key ) {
        if( !current.getCentral().gateways().containsKey( gateway ) ) throw new NotFoundException( "There is no such gateway" ) ;
        String clean = key == null || key.isBlank() ? null : key.strip() ;
        if( clean != null && !clean.matches( "[\\x21-\\x7e]{1,500}" ) ) throw new InvalidRequestException( "A key has no spaces or special characters" ) ;
        String secret = clean == null ? null : secrets.encrypt( clean ) ;
        tx.executeWithoutResult( s -> dao.saveSecret( gateway, secret, clock.instant() ) ) ;
        events.record( clean == null ? "GATEWAY_KEY_REMOVED" : "GATEWAY_KEY_CHANGED", gateway, null ) ;
        reload() ;
    }

    public List<VersionRow> versions( long appId ) { return dao.versions( appId ) ; }

    public VersionRow version( long id ) { return dao.find( id ).orElseThrow( () -> new NotFoundException( "There is no such version" ) ) ; }

    public App app( long id ) {
        App app = current.getApps().get( id ) ;
        if( app == null ) throw new NotFoundException( "There is no such application" ) ;
        return app ;
    }

    /** What is wrong with the routing of an application, as it is now. */
    public List<String> problemsOf( App app ) { return SetupChecker.check( app.setup(), current.getCentral(), app.bounds() ) ; }

    private List<String> brokenBy( CentralSetup setup ) {
        return current.getApps().values().stream().flatMap( a -> SetupChecker.check( a.setup(), setup, a.bounds() ).stream()
                .map( p -> a.name() + ": " + p ) ).sorted().toList() ;
    }

    private void checkBase( Long base, Long now ) {
        if( !Objects.equals( base, now ) ) throw new ConflictException( "Somebody has changed this in the meantime. Load it again" ) ;
    }

    private void checkBounds( Bounds b ) {
        if( b.tiers() == null || b.tiers().isEmpty() ) throw new InvalidRequestException( "An application needs at least one tier" ) ;
        if( b.dailyBudget() == null || b.monthlyBudget() == null || b.dailyBudget().signum() < 0 || b.monthlyBudget().signum() < 0
            || b.dailyBudget().compareTo( BigDecimal.valueOf( 100_000 ) ) > 0 || b.monthlyBudget().compareTo( BigDecimal.valueOf( 100_000 ) ) > 0 ) {
            throw new InvalidRequestException( "A budget must be from 0 to 100000 dollars" ) ;
        }
        if( b.maxWaiting() < 1 || b.maxWaiting() > 100_000 ) throw new InvalidRequestException( "The longest queue must be from 1 to 100000" ) ;
        if( b.models() != null ) {
            b.models().stream().filter( m -> !current.getCentral().models().containsKey( m ) ).findFirst()
             .ifPresent( m -> { throw new InvalidRequestException( "There is no model " + m ) ; } ) ;
        }
    }

    private void refuse( List<String> problems ) {
        if( !problems.isEmpty() ) throw new InvalidRequestException( "Not saved: " + String.join( "; ", problems ) ) ;
    }

    private <T> T parse( String content, Class<T> type ) {
        try {
            T value = strict.readValue( content, type ) ;
            if( value == null ) throw new InvalidRequestException( "The configuration is empty" ) ;
            return value ;
        }
        catch( JacksonException e ) {
            String at = e.getPath().stream().map( r -> r.getPropertyName() == null ? "[" + r.getIndex() + "]" : r.getPropertyName() )
                         .collect( Collectors.joining( "." ) ) ;
            throw new InvalidRequestException( "Not a configuration" + ( at.isEmpty() ? "" : ", at " + at ) + ": " + e.getOriginalMessage() ) ;
        }
    }

    private static String noteOf( String note ) {
        if( note == null || note.isBlank() ) return null ;
        String clean = note.strip() ;
        return clean.length() > 255 ? clean.substring( 0, 255 ) : clean ;
    }

    private void reload() {
        current = load() ;
        listeners.forEach( Runnable::run ) ;
    }

    private SetupSet load() {
        VersionRow central = dao.latest( SetupDao.CENTRAL ).orElse( null ) ;
        CentralSetup setup = central == null ? CentralSetup.empty() : strict.readValue( central.content(), CentralSetup.class ) ;
        Map<Long, App> all = new LinkedHashMap<>() ;
        for( AppRow a : apps.findAll() ) {
            VersionRow v = dao.latest( a.id() ).orElse( null ) ;
            AppSetup routing = v == null ? new AppSetup( null, null ) : strict.readValue( v.content(), AppSetup.class ) ;
            all.put( a.id(), new App( a.id(), a.name(), a.enabled(), bounds( a ), routing, v == null ? null : v.id() ) ) ;
        }
        Map<String, String> keys = new HashMap<>() ;
        dao.secrets().forEach( ( gateway, s ) -> secrets.decrypt( s ).ifPresent( k -> keys.put( gateway, k ) ) ) ;
        return new SetupSet( setup, central == null ? null : central.id(), all, keys ) ;
    }

    private Bounds bounds( AppRow a ) {
        Set<Tier> tiers = EnumSet.copyOf( Arrays.stream( a.tiers().split( "," ) ).map( Tier::valueOf ).toList() ) ;
        List<String> models = a.allowedModels() == null ? null : List.of( strict.readValue( a.allowedModels(), String[].class ) ) ;
        return new Bounds( tiers, models, a.dailyBudget(), a.monthlyBudget(), a.mayPin(), a.httpsOnly(), a.maxWaiting() ) ;
    }

    private AppRow row( long id, String name, boolean enabled, Bounds b ) {
        return new AppRow( id, name, enabled, b.tiers().stream().sorted().map( Enum::name ).collect( Collectors.joining( "," ) ),
                           b.models() == null ? null : strict.writeValueAsString( b.models() ), b.dailyBudget(), b.monthlyBudget(),
                           b.mayPin(), b.httpsOnly(), b.maxWaiting() ) ;
    }
}
