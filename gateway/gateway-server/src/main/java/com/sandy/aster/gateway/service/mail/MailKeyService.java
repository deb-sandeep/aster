package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.gateway.dao.mail.MailKey;
import com.sandy.aster.gateway.dao.mail.repo.MailKeyRepo;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.session.LoginThrottle;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/** Keys for other systems at home. Each has its own, so that one can be revoked without the others. */
@Service
@RequiredArgsConstructor
public class MailKeyService {

    private static final String PREFIX = "aster_" ;
    private static final String NAME = "[A-Za-z0-9][A-Za-z0-9 ._-]{0,63}" ;

    /** @param key Shown once, and stored nowhere */
    public record NewKey( long id, String key ) {}

    private final MailKeyRepo repo ;
    private final LoginThrottle throttle ;
    private final AuditService audit ;

    private final SecureRandom random = new SecureRandom() ;

    public List<MailKey> getAll() {
        return repo.findAllByOrderByName() ;
    }

    public NewKey create( String name ) {
        String clean = name == null ? "" : name.strip() ;
        if( !clean.matches( NAME ) ) throw new InvalidRequestException( "A name has letters, digits, spaces, '.', '_' and '-'" ) ;
        // Also a revoked one, or its mails would seem to come from the new one
        if( repo.existsByName( clean ) ) throw new ConflictException( "There is or was a key with this name" ) ;
        byte[] bytes = new byte[ 32 ] ;
        random.nextBytes( bytes ) ;
        String key = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString( bytes ) ;
        MailKey row = new MailKey() ;
        row.setName( clean ) ;
        row.setKeyHash( hash( key ) ) ;
        row.setCreatedAt( Instant.now() ) ;
        repo.save( row ) ;
        audit.record( "MAIL_KEY_CREATED", clean, null ) ;
        return new NewKey( row.getId(), key ) ;
    }

    public void revoke( long id ) {
        MailKey key = repo.findById( id ).orElseThrow( () -> new NotFoundException( "There is no such key" ) ) ;
        if( key.getRevokedAt() != null ) return ;
        key.setRevokedAt( Instant.now() ) ;
        repo.save( key ) ;
        audit.record( "MAIL_KEY_REVOKED", key.getName(), null ) ;
    }

    /**
     * @param key     Can be null
     * @param address Where the request comes from. Wrong keys slow it down
     * @return The name of the key
     */
    public String check( String key, String address ) {
        MailKey found = key == null ? null : repo.findByKeyHash( hash( key ) ).orElse( null ) ;
        if( found == null || found.getRevokedAt() != null ) {
            // Apart from logins, so that a script with an old key doesn't lock out the people at the same machine
            if( key != null ) throttle.attempt( "mail key from " + address, "mail " + address ) ;
            throw new WrongKeyException() ;
        }
        found.setLastUsedAt( Instant.now() ) ;
        repo.save( found ) ;
        return found.getName() ;
    }

    private static String hash( String key ) {
        try {
            return HexFormat.of().formatHex( MessageDigest.getInstance( "SHA-256" )
                                                          .digest( key.getBytes( StandardCharsets.UTF_8 ) ) ) ;
        }
        catch( NoSuchAlgorithmException e ) {
            throw new IllegalStateException( e ) ;
        }
    }
}
