package com.sandy.aster.core.api;

import org.springframework.http.ResponseEntity;

/**
 * Wraps every API response: the functional data and the result of the call.
 * API methods return success(). Failures are thrown as exceptions, and
 * translated to an AR in one place.
 */
public record AR<T>( T data, ExecutionResult executionResult ) {

    public enum Status { OK, ERROR }

    /**
     * @param errorId The request ID, which finds the matching log lines.
     *                Null on success.
     */
    public record ExecutionResult( Status status, String message, String errorId ) {}

    private static final ExecutionResult OK =
            new ExecutionResult( Status.OK, "Processing success", null ) ;

    public static ResponseEntity<AR<String>> success() {
        return success( "Success" ) ;
    }

    public static <T> ResponseEntity<AR<T>> success( T data ) {
        return ResponseEntity.ok( new AR<>( data, OK ) ) ;
    }

    public static <T> AR<T> error( String message, String errorId, T data ) {
        return new AR<>( data, new ExecutionResult( Status.ERROR, message, errorId ) ) ;
    }
}
