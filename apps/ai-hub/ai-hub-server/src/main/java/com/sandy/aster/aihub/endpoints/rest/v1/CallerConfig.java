package com.sandy.aster.aihub.endpoints.rest.v1;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
class CallerConfig implements WebMvcConfigurer {

    private final KeyInterceptor keys ;

    @Override
    public void addInterceptors( InterceptorRegistry registry ) { registry.addInterceptor( keys ).addPathPatterns( "/v1/**" ) ; }
}
