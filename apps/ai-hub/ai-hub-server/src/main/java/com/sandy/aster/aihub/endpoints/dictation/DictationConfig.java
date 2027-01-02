package com.sandy.aster.aihub.endpoints.dictation;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@RequiredArgsConstructor
class DictationConfig implements WebSocketConfigurer {

    private final DictationSocket socket ;

    /** Pages of any application may connect. The ticket decides, and nothing else that a browser sends counts. */
    @Override
    public void registerWebSocketHandlers( WebSocketHandlerRegistry registry ) {
        registry.addHandler( socket, "/v1/Dictation/Live" ).setAllowedOriginPatterns( "*" ) ;
    }
}
