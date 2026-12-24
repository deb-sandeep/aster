package com.sandy.aster.gateway.routing;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.log.RequestId;
import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.registry.HostedApp;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.server.mvc.common.MvcUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import java.io.IOException;
import java.net.URI;

import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.web.servlet.function.RequestPredicates.path;

/**
 * Forwards API calls and WebSockets to the application's server. One route
 * for all of them, which looks up its target for each request.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class ApiRoute {

    private static final String PRIVATE = "/actuator" ;

    private final AppRegistry registry ;
    private final CurrentUser currentUser ;

    @Bean
    RouterFunction<ServerResponse> appApis() {
        return route( "app-apis" )
                .route( path( "/api/{app}/**" ).and( path( GatewayApiInterceptor.ROOT + "/**" ).negate() ),
                        http() )
                .before( this::prepare )
                .after( this::removeRequestId )
                .onError( ResourceAccessException.class, this::appIsDown )
                .onError( IOException.class, this::appIsDown )
                .build() ;
    }

    private ServerRequest prepare( ServerRequest request ) {
        AppPath target = AppPath.parse( request.uri().getRawPath(), AppPath.API ) ;
        HostedApp app = registry.find( target.appId() )
                .filter( a -> a.manifest().server() != null && !isPrivate( target.rest() ) )
                .orElseThrow( () -> new NotFoundException( "Not found" ) ) ;

        // The same text is checked here and forwarded below
        String path = target.rest().isEmpty() ? "/" : target.rest() ;
        app.rules().check( request.method().name(), path, currentUser ) ;

        String root = "http://127.0.0.1:" + app.manifest().server().port() ;
        String query = request.uri().getRawQuery() ;
        ServerRequest forwarded = ServerRequest.from( request )
                .uri( URI.create( root + path + ( query == null ? "" : "?" + query ) ) )
                .build() ;
        MvcUtils.setRequestUrl( forwarded, URI.create( root ) ) ;
        return forwarded ;
    }

    // The gateway has already set it, to the same value
    private ServerResponse removeRequestId( ServerRequest request, ServerResponse response ) {
        // The headers of the gateway's own answers can't be changed
        if( response.headers().containsHeader( RequestId.HEADER ) ) {
            response.headers().remove( RequestId.HEADER ) ;
        }
        return response ;
    }

    private boolean isPrivate( String path ) {
        return path.equals( PRIVATE ) || path.startsWith( PRIVATE + "/" ) ;
    }

    private ServerResponse appIsDown( Throwable e, ServerRequest request ) {
        log.warn( "Call to {} failed: {}", request.uri(), e.getMessage() ) ;
        return ServerResponse.status( HttpStatus.SERVICE_UNAVAILABLE )
                .contentType( MediaType.APPLICATION_JSON )
                .body( AR.error( "The application is down", RequestId.current(), null ) ) ;
    }
}
