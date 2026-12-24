package com.sandy.aster.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class GatewayServer {

    public static void main( String[] args ) {
        SpringApplication.run( GatewayServer.class, args ) ;
    }
}
