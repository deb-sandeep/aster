package com.sandy.aster.gateway.service.mail;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.gateway.service.session.UserRoles;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;

/**
 * Encrypts what must not be readable in the database, which is in backups
 * and gets copied to development machines. The key is a file outside it.
 */
@Slf4j
@Component
class SecretBox {

    private static final int KEY_BYTES = 32 ;
    private static final int NONCE_BYTES = 12 ;
    private static final int TAG_BITS = 128 ;
    private static final String CIPHER = "AES/GCM/NoPadding" ;

    private final Path keyFile ;
    private final SecureRandom random = new SecureRandom() ;

    SecretBox( AsterProperties aster ) {
        this.keyFile = aster.home().resolve( "config" ).resolve( UserRoles.GATEWAY ).resolve( "mail.key" ) ;
    }

    synchronized String encrypt( String text ) {
        try {
            byte[] nonce = randomBytes( NONCE_BYTES ) ;
            byte[] secret = cipher( Cipher.ENCRYPT_MODE, readOrCreateKey(), nonce )
                    .doFinal( text.getBytes( StandardCharsets.UTF_8 ) ) ;
            byte[] all = Arrays.copyOf( nonce, nonce.length + secret.length ) ;
            System.arraycopy( secret, 0, all, nonce.length, secret.length ) ;
            return Base64.getEncoder().encodeToString( all ) ;
        }
        catch( GeneralSecurityException e ) {
            throw new IllegalStateException( e ) ;
        }
        catch( IOException e ) {
            throw new UncheckedIOException( "Can't use " + keyFile, e ) ;
        }
    }

    /** @return Empty if the key is missing, or another one than it was encrypted with */
    synchronized Optional<String> decrypt( String encrypted ) {
        if( encrypted == null || !Files.exists( keyFile ) ) return Optional.empty() ;
        try {
            byte[] all = Base64.getDecoder().decode( encrypted ) ;
            byte[] text = cipher( Cipher.DECRYPT_MODE, readKey(), Arrays.copyOf( all, NONCE_BYTES ) )
                    .doFinal( all, NONCE_BYTES, all.length - NONCE_BYTES ) ;
            return Optional.of( new String( text, StandardCharsets.UTF_8 ) ) ;
        }
        catch( GeneralSecurityException | IOException | RuntimeException e ) {
            log.error( "Can't decrypt a password with {}: {}", keyFile.getFileName(), e.toString() ) ;
            return Optional.empty() ;
        }
    }

    private Cipher cipher( int mode, byte[] key, byte[] nonce ) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance( CIPHER ) ;
        cipher.init( mode, new SecretKeySpec( key, "AES" ), new GCMParameterSpec( TAG_BITS, nonce ) ) ;
        return cipher ;
    }

    private byte[] readKey() throws IOException {
        return Base64.getDecoder().decode( Files.readString( keyFile ).strip() ) ;
    }

    private byte[] readOrCreateKey() throws IOException {
        if( Files.exists( keyFile ) ) return readKey() ;
        byte[] key = randomBytes( KEY_BYTES ) ;
        Files.createDirectories( keyFile.getParent() ) ;
        Path temp = keyFile.resolveSibling( "mail.key.tmp" ) ;
        Files.deleteIfExists( temp ) ;
        // Private from the first moment
        Files.createFile( temp, PosixFilePermissions.asFileAttribute( PosixFilePermissions.fromString( "rw-------" ) ) ) ;
        Files.writeString( temp, Base64.getEncoder().encodeToString( key ) ) ;
        Files.move( temp, keyFile, StandardCopyOption.ATOMIC_MOVE ) ;
        return key ;
    }

    private byte[] randomBytes( int count ) {
        byte[] bytes = new byte[ count ] ;
        random.nextBytes( bytes ) ;
        return bytes ;
    }
}
