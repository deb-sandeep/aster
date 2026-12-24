package com.sandy.aster.core.api.internal;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.AsterException;
import com.sandy.aster.core.log.RequestId;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/** Translates every exception thrown by an API method to an AR. */
@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

    static final String SYSTEM_ERROR = "System error" ;

    @ExceptionHandler( AsterException.class )
    public ResponseEntity<AR<Object>> handle( AsterException e ) {
        if( e.getStatus() == HttpStatus.FORBIDDEN ) {
            log.warn( "Refused: {}", e.getMessage() ) ;
        }
        else {
            log.info( "Rejected with {}: {}", e.getStatus().value(), e.getMessage() ) ;
        }
        return respond( e.getStatus(), HttpHeaders.EMPTY, e.getMessage(), e.getData() ) ;
    }

    @ExceptionHandler( HttpMessageNotReadableException.class )
    public ResponseEntity<AR<Object>> handle( HttpMessageNotReadableException e ) {
        log.info( "Unreadable request body: {}", e.getMessage() ) ;
        return respond( HttpStatus.BAD_REQUEST, HttpHeaders.EMPTY,
                        "The request body is missing or malformed", null ) ;
    }

    @ExceptionHandler( TypeMismatchException.class )
    public ResponseEntity<AR<Object>> handle( TypeMismatchException e ) {
        log.info( "Type mismatch: {}", e.getMessage() ) ;
        return respond( HttpStatus.BAD_REQUEST, HttpHeaders.EMPTY,
                        "Invalid value for '" + e.getPropertyName() + "'", null ) ;
    }

    @ExceptionHandler( Exception.class )
    public ResponseEntity<AR<Object>> handle( Exception e ) {
        // Spring's own request errors carry their status, e.g. 404 or 405
        if( e instanceof ErrorResponse er && er.getStatusCode().is4xxClientError() ) {
            String message = messageOf( er ) ;
            log.info( "Rejected with {}: {}", er.getStatusCode().value(), message ) ;
            return respond( er.getStatusCode(), er.getHeaders(), message, null ) ;
        }
        log.error( SYSTEM_ERROR, e ) ;
        return respond( HttpStatus.INTERNAL_SERVER_ERROR, HttpHeaders.EMPTY,
                        SYSTEM_ERROR, null ) ;
    }

    private String messageOf( ErrorResponse er ) {
        if( er instanceof MethodArgumentNotValidException e ) {
            return e.getBindingResult().getFieldErrors().stream()
                    .map( f -> f.getField() + " " + f.getDefaultMessage() )
                    .sorted()
                    .collect( Collectors.joining( ", " ) ) ;
        }
        return er.getBody().getDetail() ;
    }

    private ResponseEntity<AR<Object>> respond( HttpStatusCode status, HttpHeaders headers,
                                                String message, Object data ) {
        return ResponseEntity.status( status )
                .headers( headers )
                .body( AR.error( message, RequestId.current(), data ) ) ;
    }
}
