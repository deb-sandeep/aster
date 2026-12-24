package com.sandy.aster.gateway.endpoints.rest.admin.user;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.gateway.endpoints.rest.account.vo.SessionVO;
import com.sandy.aster.gateway.endpoints.rest.admin.user.vo.AppRolesVO;
import com.sandy.aster.gateway.endpoints.rest.admin.user.vo.NewPasswordVO;
import com.sandy.aster.gateway.endpoints.rest.admin.user.vo.UserVO;
import com.sandy.aster.gateway.endpoints.rest.admin.user.vo.reqres.CreateUserReq;
import com.sandy.aster.gateway.endpoints.rest.admin.user.vo.reqres.SetRolesReq;
import com.sandy.aster.gateway.endpoints.rest.admin.user.vo.reqres.UpdateUserReq;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.session.SessionService;
import com.sandy.aster.gateway.service.user.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** For admins only: see GatewayApiInterceptor. */
@RestController
@RequestMapping( "/Admin" )
@RequiredArgsConstructor
public class UserAPIs {

    private final UserService users ;
    private final SessionService sessions ;
    private final AppRegistry registry ;
    private final AuditService audit ;

    /** The roles that can be granted, by application. */
    @GetMapping( "/Role" )
    public ResponseEntity<AR<List<AppRolesVO>>> getRoles() {
        return AR.success( registry.all().stream()
                .filter( a -> !a.manifest().roles().isEmpty() )
                .map( a -> new AppRolesVO( a.id(), a.manifest().name(), a.manifest().roles() ) ).toList() ) ;
    }

    @GetMapping( "/User" )
    public ResponseEntity<AR<List<UserVO>>> getUsers() {
        return AR.success( users.getUsers().stream()
                                .map( u -> new UserVO( u, users.getRoles( u.getId() ) ) ).toList() ) ;
    }

    @GetMapping( "/User/{id}" )
    public ResponseEntity<AR<UserVO>> getUser( @PathVariable long id ) {
        return AR.success( new UserVO( users.getUser( id ), users.getRoles( id ) ) ) ;
    }

    @PostMapping( "/User" )
    public ResponseEntity<AR<NewPasswordVO>> createUser( @Valid @RequestBody CreateUserReq req ) {
        return AR.success( new NewPasswordVO(
                users.create( req.loginName(), req.displayName(), req.gatewayRole() ) ) ) ;
    }

    @PutMapping( "/User/{id}" )
    public ResponseEntity<AR<UserVO>> updateUser( @PathVariable long id, @Valid @RequestBody UpdateUserReq req ) {
        users.update( id, req.displayName(), req.gatewayRole(), req.enabled() ) ;
        return getUser( id ) ;
    }

    @DeleteMapping( "/User/{id}" )
    public ResponseEntity<AR<String>> deleteUser( @PathVariable long id ) {
        users.delete( id ) ;
        return AR.success() ;
    }

    @PostMapping( "/User/{id}/ResetPassword" )
    public ResponseEntity<AR<NewPasswordVO>> resetPassword( @PathVariable long id ) {
        return AR.success( new NewPasswordVO( users.resetPassword( id ) ) ) ;
    }

    @PutMapping( "/User/{id}/Role" )
    public ResponseEntity<AR<UserVO>> setRoles( @PathVariable long id, @Valid @RequestBody SetRolesReq req ) {
        users.setRoles( id, req.appId(), req.roles() ) ;
        return getUser( id ) ;
    }

    @GetMapping( "/User/{id}/Session" )
    public ResponseEntity<AR<List<SessionVO>>> getSessions( @PathVariable long id ) {
        return AR.success( sessions.getSessions( id ).stream().map( s -> new SessionVO( s, false ) ).toList() ) ;
    }

    @DeleteMapping( "/User/{id}/Session" )
    public ResponseEntity<AR<String>> endSessions( @PathVariable long id ) {
        String name = users.getUser( id ).getLoginName() ;
        sessions.endAll( id ) ;
        audit.record( "SESSIONS_ENDED", name, null ) ;
        return AR.success() ;
    }
}
