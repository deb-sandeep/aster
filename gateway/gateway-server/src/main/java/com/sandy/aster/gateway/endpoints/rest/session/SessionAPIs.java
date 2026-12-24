package com.sandy.aster.gateway.endpoints.rest.session;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.endpoints.rest.session.vo.SessionUserVO;
import com.sandy.aster.gateway.service.session.SessionUsers;
import com.sandy.aster.gateway.service.session.UserRoles;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping( "/Session" )
@RequiredArgsConstructor
public class SessionAPIs {

    private final SessionUsers sessionUsers ;
    private final UserRoles userRoles ;

    /** The data is null for a guest. The roles are those in the given application. */
    @GetMapping( "/Me" )
    public ResponseEntity<AR<SessionUserVO>> getMe( @RequestParam String app, HttpServletRequest request ) {
        return AR.success( sessionUsers.find( request )
                .map( u -> SessionUserVO.of( u, app, userRoles ) ).orElse( null ) ) ;
    }

    @PostMapping( "/Logout" )
    public ResponseEntity<AR<String>> logout( HttpServletRequest request, HttpServletResponse response ) {
        sessionUsers.logout( request, response ) ;
        return AR.success() ;
    }
}
