package com.sandy.aster.gateway.endpoints.rest.mail;

import com.sandy.aster.gateway.endpoints.rest.ClientAddress;
import com.sandy.aster.gateway.service.mail.MailKeyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.servlet.HandlerInterceptor;

/** Checks the key before the mail is read, so that nobody without one can upload anything. */
@RequiredArgsConstructor
public class MailKeyInterceptor implements HandlerInterceptor {

    static final String KEY_NAME = "aster.mail-key-name" ;

    private static final String BEARER = "Bearer " ;

    private final MailKeyService keys ;

    @Override
    public boolean preHandle( HttpServletRequest request, HttpServletResponse response, Object handler ) {
        String header = request.getHeader( "Authorization" ) ;
        String key = header != null && header.regionMatches( true, 0, BEARER, 0, BEARER.length() )
                   ? header.substring( BEARER.length() ).strip() : null ;
        request.setAttribute( KEY_NAME, keys.check( key, ClientAddress.of( request ) ) ) ;
        return true ;
    }
}
