package com.sandy.aster.gateway.service.user;

import com.sandy.aster.core.api.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordsTest {

    @Test
    void aNewPasswordNeedsFourCharacters() {
        Passwords passwords = new Passwords( 4 ) ;
        passwords.checkNew( "abcd" ) ;
        assertThatThrownBy( () -> passwords.checkNew( "abc" ) ).isInstanceOf( InvalidRequestException.class )
                .hasMessage( "A password needs 4 to 72 characters" ) ;
    }

    @Test
    void hashingIsSlowUnlessATestSaysOtherwise() {
        try( var context = new AnnotationConfigApplicationContext( Passwords.class ) ) {
            Passwords passwords = context.getBean( Passwords.class ) ;
            String hash = passwords.hash( "correct horse battery" ) ;
            assertThat( hash ).startsWith( "$2a$11$" ) ;
            assertThat( passwords.matches( "correct horse battery", hash ) ).isTrue() ;
            assertThat( passwords.matches( "correct horse", hash ) ).isFalse() ;
            // An unknown user, and passwords that bcrypt can't use
            assertThat( passwords.matches( "x", null ) ).isFalse() ;
            assertThat( passwords.matches( null, hash ) ).isFalse() ;
            assertThat( passwords.matches( "x".repeat( 73 ), hash ) ).isFalse() ;
        }
    }
}
