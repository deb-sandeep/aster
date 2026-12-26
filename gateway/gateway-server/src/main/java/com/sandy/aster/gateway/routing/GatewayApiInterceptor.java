package com.sandy.aster.gateway.routing;

import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.core.security.CurrentUser;
import com.sandy.aster.gateway.service.access.Access;
import com.sandy.aster.gateway.service.access.AccessRules;
import com.sandy.aster.gateway.service.session.UserRoles;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;

/**
 * Checks access to the gateway's own API, which has no app.json. It includes
 * core's endpoints, such as settings and jobs, so what isn't listed is for
 * admins.
 */
public class GatewayApiInterceptor implements HandlerInterceptor {

    public static final String ROOT = "/api/" + UserRoles.GATEWAY ;

    public static final String MAIL = "/Mail" ;

    private static final AccessRules RULES = new AccessRules( new Manifest.Api(
            Access.ROLE + UserRoles.ADMIN,
            List.of( new Manifest.Rule( List.of( "GET" ), "/Launchpad", Access.OPEN ),
                     new Manifest.Rule( null, "/Session/**", Access.OPEN ),
                     // Checks the session itself: a user who must do this counts as a guest
                     new Manifest.Rule( List.of( "PUT" ), "/Account/Password", Access.OPEN ),
                     new Manifest.Rule( null, "/Account/**", Access.LOGIN ),
                     // Answers null to a guest
                     new Manifest.Rule( List.of( "GET" ), "/Alert/Count", Access.OPEN ),
                     new Manifest.Rule( null, "/Alert/**", Access.LOGIN ),
                     // For other systems, with a key: see MailKeyInterceptor
                     new Manifest.Rule( List.of( "POST" ), MAIL, Access.OPEN ),
                     new Manifest.Rule( null, "/ClientDataStore/Personal/**", Access.LOGIN ) ) ) ) ;

    private final CurrentUser currentUser ;

    public GatewayApiInterceptor( CurrentUser currentUser ) {
        this.currentUser = currentUser ;
    }

    @Override
    public boolean preHandle( HttpServletRequest request, HttpServletResponse response, Object handler ) {
        RULES.check( request.getMethod(), request.getRequestURI().substring( ROOT.length() ), currentUser ) ;
        return true ;
    }
}
