package com.sandy.aster.gateway.service.session;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Until there are user accounts, nobody can log in to a deployed gateway. */
@Component
@Profile( "!dev" )
public class GuestsOnly implements SessionUsers {

    @Override
    public Optional<GatewayUser> get( HttpServletRequest request ) {
        return Optional.empty() ;
    }

    @Override
    public void logout( HttpServletResponse response ) {
        // Nobody is logged in
    }
}
