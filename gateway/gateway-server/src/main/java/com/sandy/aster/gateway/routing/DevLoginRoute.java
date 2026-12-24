package com.sandy.aster.gateway.routing;

import com.sandy.aster.gateway.service.session.DevLogin;
import com.sandy.aster.gateway.service.session.DevSessionUsers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;
import org.springframework.web.util.UriUtils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** In place of the login page, a choice of who to be. For development only. */
@Configuration
@Conditional( DevLogin.On.class )
public class DevLoginRoute {

    private static final List<String> NAMES =
            List.of( "guest", DevSessionUsers.USER, DevSessionUsers.OPERATOR ) ;

    // Only on this server: '//host' would lead elsewhere
    private static final Pattern LOCAL = Pattern.compile( "/(?![/\\\\])[\\x21-\\x7e]*|/" ) ;

    @Bean
    @Order( 0 )
    RouterFunction<ServerResponse> devLogin() {
        return RouterFunctions.route().GET( "/login", this::login ).build() ;
    }

    private ServerResponse login( ServerRequest request ) {
        String asked = request.param( "returnTo" ).orElse( "/" ) ;
        String target = LOCAL.matcher( asked ).matches() ? asked : "/" ;
        String name = request.param( "as" ).orElse( "" ) ;
        if( NAMES.contains( name ) ) {
            return ServerResponse.status( HttpStatus.FOUND ).location( URI.create( target ) )
                    .header( "Set-Cookie", DevSessionUsers.cookieFor( name ) ).build() ;
        }

        String links = NAMES.stream().map( n -> "<p><a href=\"/login?as=" + n + "&amp;returnTo=" +
                UriUtils.encode( target, StandardCharsets.UTF_8 ) + "\">" + n + "</a></p>" )
                .collect( Collectors.joining() ) ;
        return ServerResponse.ok().contentType( MediaType.TEXT_HTML )
                .body( "<!doctype html><title>Log in</title><h1>Continue as</h1>" + links ) ;
    }
}
