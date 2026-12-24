package com.sandy.aster.core.log.internal;

import com.sandy.aster.core.log.RequestId;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Takes the request ID from the gateway, or creates one. */
@Slf4j
@Order( Ordered.HIGHEST_PRECEDENCE )
public class RequestIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal( HttpServletRequest request,
                                     HttpServletResponse response,
                                     FilterChain chain )
            throws ServletException, IOException {

        String received = request.getHeader( RequestId.HEADER ) ;
        String id = RequestId.isValid( received ) ? received : RequestId.create() ;
        long start = System.nanoTime() ;

        MDC.put( RequestId.MDC_KEY, id ) ;
        response.setHeader( RequestId.HEADER, id ) ;
        try {
            chain.doFilter( request, response ) ;
        }
        finally {
            log.debug( "{} {} -> {} in {} ms", request.getMethod(), request.getRequestURI(),
                       response.getStatus(), ( System.nanoTime() - start ) / 1_000_000 ) ;
            MDC.remove( RequestId.MDC_KEY ) ;
        }
    }
}
