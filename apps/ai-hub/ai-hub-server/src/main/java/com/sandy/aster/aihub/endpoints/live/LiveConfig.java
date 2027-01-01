package com.sandy.aster.aihub.endpoints.live;

import com.sandy.aster.core.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
class LiveConfig implements WebSocketConfigurer, HandshakeInterceptor {

    private static final String VIEWER = "viewer" ;

    private final LiveSocket socket ;
    private final CurrentUser user ;

    @Override
    public void registerWebSocketHandlers( WebSocketHandlerRegistry registry ) {
        // The gateway has compared the origin with its own address, which this server doesn't know
        registry.addHandler( socket, "/Live" ).addInterceptors( this ).setAllowedOriginPatterns( "*" ) ;
    }

    /** A page of another site could connect past the gateway on this machine, but can't pretend to be a user. */
    @Override
    public boolean beforeHandshake( ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler, Map<String, Object> attributes ) {
        if( user.hasRole( VIEWER ) ) return true ;
        response.setStatusCode( HttpStatus.FORBIDDEN ) ;
        return false ;
    }

    @Override public void afterHandshake( ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler, Exception e ) {}
}
