package com.sandy.aster.gateway.service.user;

import com.sandy.aster.core.api.InvalidRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/** Makes, checks and hashes passwords. */
@Component
public class Passwords {

    private static final int MIN_LENGTH = 10 ;
    // What bcrypt can use
    private static final int MAX_BYTES = 72 ;

    // Without characters that look alike. 16 of them are worth 78 bits.
    private static final String LETTERS = "abcdefghjkmnpqrstuvwxyz23456789" ;

    private final BCryptPasswordEncoder bcrypt ;
    private final SecureRandom random = new SecureRandom() ;
    private final String nobodysHash ;

    /** @param cost Each step doubles the time that a guess takes. Only tests lower it. */
    public Passwords( @Value( "${aster.gateway.password-cost:11}" ) int cost ) {
        this.bcrypt = new BCryptPasswordEncoder( cost ) ;
        this.nobodysHash = hash( generate() ) ;
    }

    public String generate() {
        StringBuilder text = new StringBuilder() ;
        for( int i = 0; i < 16; i++ ) {
            if( i > 0 && i % 4 == 0 ) text.append( '-' ) ;
            text.append( LETTERS.charAt( random.nextInt( LETTERS.length() ) ) ) ;
        }
        return text.toString() ;
    }

    public void checkNew( String password ) {
        if( password == null || password.length() < MIN_LENGTH || bytes( password ) > MAX_BYTES ) {
            throw new InvalidRequestException( "A password needs " + MIN_LENGTH + " to " + MAX_BYTES + " characters" ) ;
        }
    }

    public String hash( String password ) {
        return bcrypt.encode( password ) ;
    }

    /** Takes as long for an unknown user, whose hash is null, as for a known one. */
    public boolean matches( String password, String hash ) {
        boolean usable = password != null && bytes( password ) <= MAX_BYTES ;
        boolean ok = bcrypt.matches( usable ? password : "", hash == null ? nobodysHash : hash ) ;
        return ok && usable && hash != null ;
    }

    private int bytes( String password ) {
        return password.getBytes( StandardCharsets.UTF_8 ).length ;
    }
}
