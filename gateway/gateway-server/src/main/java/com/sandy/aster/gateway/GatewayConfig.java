package com.sandy.aster.gateway;

import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.gateway.endpoints.rest.mail.MailKeyInterceptor;
import com.sandy.aster.gateway.routing.GatewayApiInterceptor;
import com.sandy.aster.gateway.service.control.AppControl;
import com.sandy.aster.gateway.service.control.LaunchdControl;
import com.sandy.aster.gateway.service.control.NoControl;
import com.sandy.aster.gateway.service.mail.MailKeyService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;

@Configuration
@RequiredArgsConstructor
public class GatewayConfig implements WebMvcConfigurer {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds( 2 ) ;

    private final CurrentUser currentUser ;
    private final MailKeyService mailKeys ;

    @Bean
    AppControl appControl( Environment env ) {
        if( env.acceptsProfiles( Profiles.of( "dev" ) ) ) return new NoControl() ;
        return new LaunchdControl( Path.of( System.getProperty( "user.home" ), "Library/LaunchAgents" ), "aster." ) ;
    }

    /** Every API of the gateway, including those that come with core. */
    @Override
    public void configurePathMatch( PathMatchConfigurer configurer ) {
        configurer.addPathPrefix( GatewayApiInterceptor.ROOT,
                                  HandlerTypePredicate.forAnnotation( RestController.class ) ) ;
    }

    @Override
    public void addInterceptors( InterceptorRegistry registry ) {
        registry.addInterceptor( new GatewayApiInterceptor( currentUser ) )
                .addPathPatterns( GatewayApiInterceptor.ROOT + "/**" ) ;
        registry.addInterceptor( new MailKeyInterceptor( mailKeys ) )
                .addPathPatterns( GatewayApiInterceptor.ROOT + GatewayApiInterceptor.MAIL ) ;
    }

    /**
     * Calls the applications. HTTP/1.1, since the client would otherwise ask
     * each of them to upgrade. No read timeout: a response can last for hours.
     */
    @Bean
    ClientHttpRequestFactory clientHttpRequestFactory() {
        return new JdkClientHttpRequestFactory( HttpClient.newBuilder()
                .version( HttpClient.Version.HTTP_1_1 )
                .followRedirects( HttpClient.Redirect.NEVER )
                .connectTimeout( CONNECT_TIMEOUT )
                .build() ) ;
    }
}
