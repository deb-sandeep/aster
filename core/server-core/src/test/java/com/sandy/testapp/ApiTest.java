package com.sandy.testapp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;

import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

class ApiTest extends WebTestBase {

    @Autowired Environment env ;

    @Test
    void successIsWrapped() throws Exception {
        HttpResponse<String> r = get( "/Ok" ) ;
        assertThat( r.statusCode() ).isEqualTo( 200 ) ;
        assertThat( json( r ).at( "/data/1" ).asInt() ).isEqualTo( 2 ) ;
        assertThat( json( r ).at( "/executionResult/status" ).asString() ).isEqualTo( "OK" ) ;
    }

    @ParameterizedTest
    @CsvSource( {
            "/Throw/invalid,  400, Bad note",
            "/Throw/missing,  404, Note 12 not found",
            "/Throw/conflict, 409, Too many notes",
            "/Throw/argument, 500, System error",
            "/Throw/other,    500, System error",
            "/Number/abc,     400, Invalid value for 'n'",
            "/Operator,       401, Please log in",
    } )
    void errorsAreTranslated( String path, int status, String message ) throws Exception {
        HttpResponse<String> r = get( path ) ;
        assertThat( r.statusCode() ).isEqualTo( status ) ;
        assertThat( message( r ) ).isEqualTo( message ) ;
        assertThat( json( r ).at( "/executionResult/errorId" ).asString() )
                .isEqualTo( r.headers().firstValue( "X-Aster-Request-Id" ).orElseThrow() ) ;
        assertThat( r.body() ).doesNotContain( "secret detail" ) ;
    }

    @Test
    void springsOwnErrorsUseTheEnvelope() throws Exception {
        HttpResponse<String> unknown = get( "/Nowhere" ) ;
        assertThat( unknown.statusCode() ).isEqualTo( 404 ) ;
        assertThat( json( unknown ).at( "/executionResult/status" ).asString() ).isEqualTo( "ERROR" ) ;

        HttpResponse<String> wrongMethod = post( "/Ok", "{}" ) ;
        assertThat( wrongMethod.statusCode() ).isEqualTo( 405 ) ;
        assertThat( wrongMethod.headers().firstValue( "Allow" ) ).isPresent() ;
    }

    @Test
    void errorsCanCarryData() throws Exception {
        assertThat( json( get( "/Throw/invalid" ) ).at( "/data/0" ).asString() ).isEqualTo( "e1" ) ;
    }

    @Test
    void badBodiesAreRejected() throws Exception {
        HttpResponse<String> blank = post( "/Note", "{\"text\":\" \"}" ) ;
        assertThat( blank.statusCode() ).isEqualTo( 400 ) ;
        assertThat( message( blank ) ).startsWith( "text " ) ;
        assertThat( post( "/Note", "{oops" ).statusCode() ).isEqualTo( 400 ) ;
        assertThat( post( "/Note", "{\"text\":\"hi\"}" ).statusCode() ).isEqualTo( 200 ) ;
    }

    @Test
    void errorIdFindsTheStackTraceInTheLog() throws Exception {
        String id = json( get( "/Throw/other" ) ).at( "/executionResult/errorId" ).asString() ;
        assertThat( log() ).containsPattern(
                "\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d{3} ERROR \\[" + id + "] ApiExceptionHandler - System error" ) ;
        assertThat( log() ).contains( "IllegalStateException: secret detail" ) ;
    }

    @Test
    void requestIdIsKeptOnlyWhenValid() throws Exception {
        assertThat( get( "/Ok", "X-Aster-Request-Id", "abc-123" )
                .headers().firstValue( "X-Aster-Request-Id" ) ).contains( "abc-123" ) ;
        assertThat( get( "/Ok", "X-Aster-Request-Id", "bad id [x]" )
                .headers().firstValue( "X-Aster-Request-Id" ).orElseThrow() ).matches( "[0-9a-f]{12}" ) ;
    }

    @Test
    void userComesFromTheHeaders() throws Exception {
        String[] user = { "X-Aster-User-Id", "7", "X-Aster-User", "asha", "X-Aster-Roles", "viewer, operator" } ;
        assertThat( json( get( "/Me", user ) ).at( "/data/id" ).asInt() ).isEqualTo( 7 ) ;
        assertThat( get( "/Operator", user ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( get( "/Operator", "X-Aster-User-Id", "8", "X-Aster-User", "ben" )
                .statusCode() ).isEqualTo( 403 ) ;
        assertThat( json( get( "/Me" ) ).at( "/data" ).isNull() ).isTrue() ;
    }

    @Test
    void defaultsAreSafe() throws Exception {
        assertThat( env.getProperty( "server.address" ) ).isEqualTo( "127.0.0.1" ) ;
        assertThat( get( "/actuator/health" ).statusCode() ).isEqualTo( 200 ) ;
        assertThat( get( "/actuator/env" ).statusCode() ).isEqualTo( 404 ) ;
    }
}
