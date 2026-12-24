package com.sandy.aster.gateway.endpoints.rest.session;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.endpoints.rest.session.vo.reqres.LoginReq;
import com.sandy.aster.gateway.service.session.DbSessionUsers;
import com.sandy.aster.gateway.service.session.DevLogin;
import com.sandy.aster.gateway.service.session.LoginService;
import com.sandy.aster.gateway.service.session.TooManyAttemptsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Conditional;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping( "/Session/Login" )
@RequiredArgsConstructor
@Conditional( DevLogin.Off.class )
public class LoginAPIs {

    private static final int MAX_DEVICE = 255 ;
    private static final int MAX_ADDRESS = 64 ;

    private final LoginService loginService ;
    private final DbSessionUsers sessionUsers ;

    /** Afterwards, /Session/Me tells who it is. */
    @PostMapping
    public ResponseEntity<AR<String>> login( @Valid @RequestBody LoginReq req, HttpServletRequest request,
                                             HttpServletResponse response ) {
        try {
            String token = loginService.login( req.loginName().strip(), req.password(),
                                               shorten( request.getHeader( "User-Agent" ), MAX_DEVICE ),
                                               shorten( addressOf( request ), MAX_ADDRESS ) ) ;
            // A new login replaces the browser's old session
            sessionUsers.logout( request, response ) ;
            sessionUsers.setCookie( response, token ) ;
            return AR.success() ;
        }
        catch( TooManyAttemptsException e ) {
            response.setHeader( "Retry-After", Long.toString( e.getSeconds() ) ) ;
            throw e ;
        }
    }

    // Caddy sets the header itself, and only programs on this machine can come without it
    private String addressOf( HttpServletRequest request ) {
        String forwarded = request.getHeader( "X-Forwarded-For" ) ;
        return forwarded == null ? request.getRemoteAddr()
                                 : forwarded.substring( forwarded.lastIndexOf( ',' ) + 1 ).strip() ;
    }

    private String shorten( String text, int max ) {
        if( text == null ) return "" ;
        return text.length() <= max ? text : text.substring( 0, max ) ;
    }
}
