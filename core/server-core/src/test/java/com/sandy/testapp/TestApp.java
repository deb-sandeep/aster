package com.sandy.testapp;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** An application that only adds the dependency, to prove that is enough. */
@SpringBootApplication
public class TestApp {

    public static void main( String[] args ) {
        SpringApplication.run( TestApp.class, args ) ;
    }

    public record NoteReq( @NotBlank String text ) {}

    @RestController
    @RequiredArgsConstructor
    public static class TestAPIs {

        private final CurrentUser currentUser ;

        @GetMapping( "/Ok" )
        public ResponseEntity<AR<List<Integer>>> ok() {
            return AR.success( List.of( 1, 2 ) ) ;
        }

        @GetMapping( "/Throw/{what}" )
        public ResponseEntity<AR<String>> fail( @PathVariable String what ) {
            throw switch( what ) {
                case "invalid"  -> new InvalidRequestException( "Bad note", List.of( "e1" ) ) ;
                case "missing"  -> new NotFoundException( "Note 12 not found" ) ;
                case "conflict" -> new ConflictException( "Too many notes" ) ;
                case "argument" -> new IllegalArgumentException( "secret detail" ) ;
                default         -> new IllegalStateException( "secret detail" ) ;
            } ;
        }

        @GetMapping( "/Number/{n}" )
        public ResponseEntity<AR<Integer>> number( @PathVariable int n ) {
            return AR.success( n ) ;
        }

        @PostMapping( "/Note" )
        public ResponseEntity<AR<String>> note( @Valid @RequestBody NoteReq req ) {
            return AR.success( req.text() ) ;
        }

        @GetMapping( "/Me" )
        public ResponseEntity<AR<AsterUser>> me() {
            return AR.success( currentUser.get().orElse( null ) ) ;
        }

        @GetMapping( "/Operator" )
        public ResponseEntity<AR<String>> operator() {
            return AR.success( currentUser.requireRole( "operator" ).loginName() ) ;
        }
    }
}
