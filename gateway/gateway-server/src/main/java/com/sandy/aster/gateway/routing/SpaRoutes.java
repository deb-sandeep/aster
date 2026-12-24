package com.sandy.aster.gateway.routing;

import com.sandy.aster.core.AsterProperties;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.gateway.service.access.Access;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.registry.HostedApp;
import com.sandy.aster.gateway.service.session.UserRoles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.function.RequestPredicate;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;
import org.springframework.web.util.UriUtils;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Set;

import static org.springframework.web.servlet.function.RequestPredicates.methods;
import static org.springframework.web.servlet.function.RequestPredicates.path;

/** The files of every application's SPAs, and of the gateway's own. */
@Configuration
public class SpaRoutes {

    private static final RequestPredicate READS = methods( HttpMethod.GET, HttpMethod.HEAD ) ;

    private final AppRegistry registry ;
    private final CurrentUser currentUser ;
    private final Path launchpad ;

    public SpaRoutes( AppRegistry registry, CurrentUser currentUser, AsterProperties aster ) {
        this.registry = registry ;
        this.currentUser = currentUser ;
        this.launchpad = aster.home().resolve( "apps" ).resolve( UserRoles.GATEWAY )
                              .resolve( "current/ui/home" ) ;
    }

    @Bean
    @Order( 10 )
    RouterFunction<ServerResponse> appSpas() {
        return RouterFunctions.route( READS.and( path( "/apps/{app}/{spa}/**" ) ), this::serveApp ) ;
    }

    /** Last, since it answers every address that nothing else wants. */
    @Bean
    @Order( 100 )
    RouterFunction<ServerResponse> gatewaySpa() {
        RequestPredicate reserved = path( "/api/**" ).or( path( "/apps/**" ) ).or( path( "/actuator/**" ) ) ;
        return RouterFunctions.route( READS.and( reserved.negate() ),
                r -> SpaFiles.serve( r, launchpad, r.uri().getRawPath() ) ) ;
    }

    private ServerResponse serveApp( ServerRequest request ) throws IOException {
        AppPath target = AppPath.parse( request.uri().getRawPath(), AppPath.FILES ) ;
        String spaId = request.pathVariable( "spa" ) ;
        HostedApp app = registry.find( target.appId() )
                .orElseThrow( () -> new NotFoundException( "Not found" ) ) ;
        Manifest.Spa spa = app.spa( spaId ).orElseThrow( () -> new NotFoundException( "Not found" ) ) ;

        Set<String> roles = currentUser.get().map( AsterUser::roles ).orElse( null ) ;
        if( !Access.allows( spa.access(), roles ) ) {
            return roles == null ? toLogin( request ) : notAllowed() ;
        }

        String path = target.rest().substring( 1 + spaId.length() ) ;
        // Without the final '/', the page's relative addresses would be wrong
        if( path.isEmpty() ) return redirect( request.uri().getRawPath() + "/" + queryOf( request ) ) ;
        return SpaFiles.serve( request, app.spaFolder( spaId ), path ) ;
    }

    private ServerResponse toLogin( ServerRequest request ) {
        String address = request.uri().getRawPath() + queryOf( request ) ;
        return redirect( "/login?returnTo=" + UriUtils.encode( address, StandardCharsets.UTF_8 ) ) ;
    }

    private String queryOf( ServerRequest request ) {
        String query = request.uri().getRawQuery() ;
        return query == null ? "" : "?" + query ;
    }

    private ServerResponse redirect( String address ) {
        return ServerResponse.status( HttpStatus.FOUND ).location( URI.create( address ) )
                             .header( "Cache-Control", "no-store" ).build() ;
    }

    private ServerResponse notAllowed() {
        return ServerResponse.status( HttpStatus.FORBIDDEN ).contentType( MediaType.TEXT_HTML ).body(
                "<!doctype html><title>Not allowed</title><h1>Not allowed</h1>" +
                "<p>You don't have the role this application needs.</p><p><a href=\"/\">Home</a></p>" ) ;
    }
}
