package com.sandy.aster.aihub.endpoints.rest.v1;

import com.sandy.aster.aihub.service.ask.HubException;
import com.sandy.aster.aihub.service.setup.KeyService;
import com.sandy.aster.aihub.service.setup.SetupSet.App;
import com.sandy.aster.core.alert.Alert;
import com.sandy.aster.core.alert.Alerts;
import com.sandy.aster.core.alert.Severity;
import com.sandy.aster.core.api.AsterException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Checks the key before anything of the request is read. */
@Component
@RequiredArgsConstructor
public class KeyInterceptor implements HandlerInterceptor {

    static final String APP_ID = "ai-hub.app-id" ;

    private static final String BEARER = "Bearer " ;
    private static final Set<String> OPENAI = Set.of( "/v1/chat/completions", "/v1/audio/transcriptions" ) ;

    private final KeyService keys ;
    private final Alerts alerts ;
    private final OpenAiFormat openAi ;

    @Override
    public boolean preHandle( HttpServletRequest request, HttpServletResponse response, Object handler ) throws IOException {
        try {
            request.setAttribute( APP_ID, check( request, response ).id() ) ;
            return true ;
        }
        catch( AsterException e ) {
            if( !OPENAI.contains( request.getRequestURI() ) ) throw e ;
            openAi.writeError( response, e.getStatus(), e.getMessage() ) ;
            return false ;
        }
    }

    private App check( HttpServletRequest request, HttpServletResponse response ) {
        String header = request.getHeader( "Authorization" ) ;
        String key = header != null && header.regionMatches( true, 0, BEARER, 0, BEARER.length() ) ? header.substring( BEARER.length() ).strip() : null ;
        String address = addressOf( request ) ;
        App app = keys.check( key, address ).orElse( null ) ;
        if( app == null ) {
            if( keys.isBlocked( address ) ) {
                response.setHeader( "Retry-After", "60" ) ;
                throw new HubException( HttpStatus.TOO_MANY_REQUESTS, "Too many wrong keys. Wait a minute", null ) ;
            }
            throw new HubException( HttpStatus.UNAUTHORIZED, key == null ? "Send a key as 'Authorization: Bearer <key>'" : "The key is wrong or revoked", null ) ;
        }
        if( app.bounds().httpsOnly() && isPlainHttp( request ) ) {
            alerts.raise( Alert.of( Severity.ERROR, "key-exposed/" + app.id(), "The AI key of " + app.name() + " was sent over HTTP" )
                               .withDetail( "It must only be sent over HTTPS, so others may have read it. Replace it" ).withLink( "hub/applications/" + app.id() ) ) ;
            throw new HubException( HttpStatus.FORBIDDEN, "This application must use HTTPS. Its key has been exposed, and should be replaced", null ) ;
        }
        if( !app.enabled() ) throw new HubException( HttpStatus.FORBIDDEN, "This application is turned off", null ) ;
        return app ;
    }

    /** Caddy tells how a request came. Without it, the request never left this machine. */
    private static boolean isPlainHttp( HttpServletRequest request ) {
        String proto = request.getHeader( "X-Forwarded-Proto" ) ;
        return proto != null && Arrays.stream( proto.split( "," ) ).map( String::strip ).anyMatch( p -> p.equalsIgnoreCase( "http" ) ) ;
    }

    /** The last address before this machine's own programs. Those before it could be made up by the caller. */
    static String addressOf( HttpServletRequest request ) {
        String forwarded = request.getHeader( "X-Forwarded-For" ) ;
        List<String> hops = forwarded == null ? List.of() : Arrays.stream( forwarded.split( "," ) ).map( String::strip ).toList() ;
        return hops.reversed().stream().filter( h -> !h.startsWith( "127." ) && !h.equals( "::1" ) && !h.equals( "0:0:0:0:0:0:0:1" ) )
                   .findFirst().orElse( request.getRemoteAddr() ) ;
    }
}
