package com.sandy.aster.aihub.service.setup;

import com.sandy.aster.aihub.dao.AppDao;
import com.sandy.aster.aihub.dao.AppDao.KeyRow;
import com.sandy.aster.aihub.service.EventLog;
import com.sandy.aster.aihub.service.audit.TrafficFiles;
import com.sandy.aster.aihub.service.setup.SetupSet.App;
import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Keys of applications. Only their hashes are stored. */
@Service
@RequiredArgsConstructor
public class KeyService {

    private static final String PREFIX = "aihub_" ;
    // Two, so that a key can be replaced without a break
    private static final int MAX_KEYS = 2 ;
    private static final int MAX_WRONG = 10 ;
    private static final int MAX_ADDRESSES = 10_000 ;
    private static final Duration MINUTE = Duration.ofMinutes( 1 ) ;

    private record Wrong( Instant since, int count ) {}

    private final AppDao dao ;
    private final SetupService setup ;
    private final EventLog events ;
    private final Clock clock ;

    private final SecureRandom random = new SecureRandom() ;
    private final Map<String, Wrong> wrong = new ConcurrentHashMap<>() ;
    private final Map<Long, Instant> touched = new ConcurrentHashMap<>() ;

    public List<KeyRow> keysOf( long appId ) { return dao.keysOf( appId ) ; }

    /** @return The key. It is shown once, and stored nowhere */
    public synchronized String create( long appId ) {
        App app = setup.app( appId ) ;
        if( dao.keysOf( appId ).stream().filter( k -> k.revokedAt() == null ).count() >= MAX_KEYS ) {
            throw new ConflictException( "There are two keys already. Revoke one first" ) ;
        }
        byte[] bytes = new byte[ 32 ] ;
        random.nextBytes( bytes ) ;
        String key = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString( bytes ) ;
        dao.insertKey( appId, hash( key ), clock.instant() ) ;
        events.record( "KEY_CREATED", app.name(), null ) ;
        return key ;
    }

    public void revoke( long appId, long keyId ) {
        if( dao.revokeKey( appId, keyId, clock.instant() ) == 0 ) throw new NotFoundException( "There is no such key" ) ;
        events.record( "KEY_REVOKED", setup.app( appId ).name(), "Key " + keyId ) ;
    }

    /** @return The application, also if it is turned off. Empty if the key is wrong */
    public Optional<App> check( String key, String address ) {
        KeyRow found = key == null || key.length() > 200 ? null : dao.findKey( hash( key ) ).orElse( null ) ;
        if( found == null ) {
            if( key != null ) countWrong( address ) ;
            return Optional.empty() ;
        }
        Instant now = clock.instant() ;
        Instant last = touched.get( found.id() ) ;
        if( last == null || last.plus( MINUTE ).isBefore( now ) ) {
            touched.put( found.id(), now ) ;
            dao.touchKey( found.id(), now ) ;
        }
        return Optional.ofNullable( setup.current().getApps().get( found.appId() ) ) ;
    }

    /** After many wrong keys, an address is no longer told that they are wrong. */
    public boolean isBlocked( String address ) {
        Wrong w = wrong.get( address ) ;
        return w != null && w.count() >= MAX_WRONG && w.since().plus( MINUTE ).isAfter( clock.instant() ) ;
    }

    private void countWrong( String address ) {
        Instant now = clock.instant() ;
        if( wrong.size() > MAX_ADDRESSES ) wrong.clear() ;
        wrong.merge( address, new Wrong( now, 1 ), ( old, n ) -> old.since().plus( MINUTE ).isBefore( now ) ? n
                                                              : new Wrong( old.since(), old.count() + 1 ) ) ;
    }

    private static String hash( String key ) { return TrafficFiles.hash( key.getBytes( StandardCharsets.UTF_8 ) ) ; }
}
