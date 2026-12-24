package com.sandy.aster.gateway.endpoints.rest.account;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.NotLoggedInException;
import com.sandy.aster.gateway.endpoints.rest.account.vo.SessionVO;
import com.sandy.aster.gateway.endpoints.rest.account.vo.reqres.ChangePasswordReq;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.session.DbSessionUsers;
import com.sandy.aster.gateway.service.session.DevLogin;
import com.sandy.aster.gateway.service.session.SessionService;
import com.sandy.aster.gateway.service.session.SessionService.Active;
import com.sandy.aster.gateway.service.user.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Conditional;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** What users do with their own account. */
@RestController
@RequestMapping( "/Account" )
@RequiredArgsConstructor
@Conditional( DevLogin.Off.class )
public class AccountAPIs {

    private final DbSessionUsers sessionUsers ;
    private final SessionService sessions ;
    private final UserService users ;
    private final AuditService audit ;

    @PutMapping( "/Password" )
    public ResponseEntity<AR<String>> changePassword( @Valid @RequestBody ChangePasswordReq req,
                                                      HttpServletRequest request ) {
        Active me = me( request ) ;
        users.changePassword( me.user().id(), req.currentPassword(), req.newPassword(), me.sessionId() ) ;
        return AR.success() ;
    }

    @GetMapping( "/Session" )
    public ResponseEntity<AR<List<SessionVO>>> getSessions( HttpServletRequest request ) {
        Active me = me( request ) ;
        return AR.success( sessions.getSessions( me.user().id() ).stream()
                                   .map( s -> new SessionVO( s, s.getId() == me.sessionId() ) ).toList() ) ;
    }

    @DeleteMapping( "/Session/{id}" )
    public ResponseEntity<AR<String>> endSession( @PathVariable long id, HttpServletRequest request ) {
        Active me = me( request ) ;
        sessions.end( me.user().id(), id ) ;
        audit.record( "SESSION_ENDED", me.user().loginName(), null ) ;
        return AR.success() ;
    }

    private Active me( HttpServletRequest request ) {
        return sessionUsers.findActive( request ).orElseThrow( NotLoggedInException::new ) ;
    }
}
