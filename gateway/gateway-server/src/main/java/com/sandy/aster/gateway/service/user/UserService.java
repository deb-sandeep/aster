package com.sandy.aster.gateway.service.user;

import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.gateway.dao.user.GatewayRole;
import com.sandy.aster.gateway.dao.user.User;
import com.sandy.aster.gateway.dao.user.UserRole;
import com.sandy.aster.gateway.dao.user.repo.UserRepo;
import com.sandy.aster.gateway.dao.user.repo.UserRoleRepo;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.registry.AppRegistry;
import com.sandy.aster.gateway.service.session.SessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** Users and their roles. What it changes applies to the very next request. */
@Service
@RequiredArgsConstructor
public class UserService {

    private static final Pattern LOGIN_NAME = Pattern.compile( "[a-z0-9][a-z0-9._-]{1,63}" ) ;
    private static final int MAX_DISPLAY_NAME = 128 ;

    /** @param password Can't be read again later */
    public record NewPassword( long userId, String password ) {}

    private final UserRepo users ;
    private final UserRoleRepo roles ;
    private final AppRegistry registry ;
    private final Passwords passwords ;
    private final SessionService sessions ;
    private final AuditService audit ;
    private final TransactionTemplate tx ;

    // ---------------- Queries ------------------------------------------------

    public List<User> getUsers() {
        return users.findAllByOrderByLoginName() ;
    }

    public User getUser( long id ) {
        return users.findById( id ).orElseThrow( () -> new NotFoundException( "User " + id + " not found" ) ) ;
    }

    /** By application ID, including applications that aren't deployed now. */
    public Map<String, Set<String>> getRoles( long userId ) {
        Map<String, Set<String>> result = new TreeMap<>() ;
        for( UserRole r : roles.findByUserId( userId ) ) {
            result.computeIfAbsent( r.getAppId(), a -> new TreeSet<>() ).add( r.getRole() ) ;
        }
        return result ;
    }

    // ---------------- Changes by an admin ------------------------------------

    public NewPassword create( String loginName, String displayName, GatewayRole role ) {
        if( loginName == null || !LOGIN_NAME.matcher( loginName ).matches() ) {
            throw new InvalidRequestException( "A login name needs 2 to 64 lowercase letters, digits, '.', '-' or '_', " +
                                               "and starts with a letter or digit" ) ;
        }
        String name = checkDisplayName( displayName ) ;
        String password = passwords.generate() ;
        String hash = passwords.hash( password ) ;
        return change( () -> {
            if( users.findByLoginName( loginName ).isPresent() ) {
                throw new ConflictException( "The login name '" + loginName + "' already exists" ) ;
            }
            User user = new User() ;
            user.setLoginName( loginName ) ;
            user.setDisplayName( name ) ;
            user.setPasswordHash( hash ) ;
            user.setGatewayRole( Objects.requireNonNull( role ) ) ;
            user.setEnabled( true ) ;
            user.setMustChangePassword( true ) ;
            user.setCreatedAt( Instant.now() ) ;
            user = users.save( user ) ;
            audit.record( "USER_CREATED", loginName, role.name() ) ;
            return new NewPassword( user.getId(), password ) ;
        } ) ;
    }

    public User update( long id, String displayName, GatewayRole role, boolean enabled ) {
        String name = checkDisplayName( displayName ) ;
        return change( () -> {
            User user = getUser( id ) ;
            if( role != GatewayRole.ADMIN || !enabled ) keepAnAdmin( user ) ;
            user.setDisplayName( name ) ;
            user.setGatewayRole( role ) ;
            user.setEnabled( enabled ) ;
            if( !enabled ) sessions.deleteAll( id, null ) ;
            audit.record( "USER_CHANGED", user.getLoginName(), role + ( enabled ? ", enabled" : ", disabled" ) ) ;
            return users.save( user ) ;
        } ) ;
    }

    public NewPassword resetPassword( long id ) {
        String password = passwords.generate() ;
        String hash = passwords.hash( password ) ;
        return change( () -> {
            User user = getUser( id ) ;
            user.setPasswordHash( hash ) ;
            user.setMustChangePassword( true ) ;
            users.save( user ) ;
            sessions.deleteAll( id, null ) ;
            audit.record( "PASSWORD_RESET", user.getLoginName(), null ) ;
            return new NewPassword( id, password ) ;
        } ) ;
    }

    public void delete( long id ) {
        change( () -> {
            User user = getUser( id ) ;
            keepAnAdmin( user ) ;
            // The database deletes its roles and sessions too
            users.delete( user ) ;
            audit.record( "USER_DELETED", user.getLoginName(), null ) ;
            return null ;
        } ) ;
    }

    /** Replaces the user's roles in one application. */
    public void setRoles( long id, String appId, Set<String> wanted ) {
        change( () -> {
            User user = getUser( id ) ;
            List<UserRole> current = roles.findByUserIdAndAppId( id, appId ) ;
            // A role that isn't declared any more can be kept or removed, not granted
            Set<String> allowed = new HashSet<>( current.stream().map( UserRole::getRole ).toList() ) ;
            registry.find( appId ).ifPresent( a -> allowed.addAll( a.manifest().roles() ) ) ;
            for( String role : wanted ) {
                if( !allowed.contains( role ) ) {
                    throw new InvalidRequestException( appId + " has no role '" + role + "'" ) ;
                }
            }

            roles.deleteAll( current.stream().filter( r -> !wanted.contains( r.getRole() ) ).toList() ) ;
            Set<String> held = new HashSet<>( current.stream().map( UserRole::getRole ).toList() ) ;
            wanted.stream().filter( r -> !held.contains( r ) )
                  .forEach( r -> roles.save( new UserRole( id, appId, r ) ) ) ;
            audit.record( "ROLES_CHANGED", user.getLoginName(), appId + ": " + new TreeSet<>( wanted ) ) ;
            return null ;
        } ) ;
    }

    // ---------------- Changes by the user ------------------------------------

    /** Ends the user's other sessions. */
    public void changePassword( long id, String current, String next, long sessionId ) {
        passwords.checkNew( next ) ;
        User found = getUser( id ) ;
        if( !passwords.matches( current, found.getPasswordHash() ) ) {
            audit.record( id, found.getLoginName(), "PASSWORD_CHANGED", found.getLoginName(),
                          AuditService.REFUSED, "Wrong current password" ) ;
            throw new InvalidRequestException( "The current password is wrong" ) ;
        }
        if( next.equals( current ) ) {
            throw new InvalidRequestException( "The new password must be different" ) ;
        }
        String hash = passwords.hash( next ) ;
        change( () -> {
            User user = getUser( id ) ;
            user.setPasswordHash( hash ) ;
            user.setMustChangePassword( false ) ;
            users.save( user ) ;
            sessions.deleteAll( id, sessionId ) ;
            audit.record( id, user.getLoginName(), "PASSWORD_CHANGED", user.getLoginName(), AuditService.OK, null ) ;
            return null ;
        } ) ;
    }

    // ---------------- From the server's command line -------------------------

    /** Creates an admin, or makes an existing user one again. Needs no login. */
    public NewPassword createOrRestoreAdmin( String loginName ) {
        User user = users.findByLoginName( loginName ).orElse( null ) ;
        if( user == null ) return create( loginName, loginName, GatewayRole.ADMIN ) ;
        update( user.getId(), user.getDisplayName(), GatewayRole.ADMIN, true ) ;
        return resetPassword( user.getId() ) ;
    }

    // ---------------- Helpers ------------------------------------------------

    /**
     * One change at a time, or two admins could remove each other at the same
     * moment. Sessions are read again after the change is saved.
     */
    private synchronized <T> T change( Supplier<T> action ) {
        try {
            return tx.execute( s -> action.get() ) ;
        }
        finally {
            sessions.forgetCached() ;
        }
    }

    private void keepAnAdmin( User user ) {
        if( user.getGatewayRole() == GatewayRole.ADMIN && user.isEnabled() &&
            users.countByGatewayRoleAndEnabledTrueAndIdNot( GatewayRole.ADMIN, user.getId() ) == 0 ) {
            throw new ConflictException( "This is the last admin" ) ;
        }
    }

    private String checkDisplayName( String name ) {
        if( name == null || name.isBlank() || name.strip().length() > MAX_DISPLAY_NAME ) {
            throw new InvalidRequestException( "A display name needs 1 to " + MAX_DISPLAY_NAME + " characters" ) ;
        }
        return name.strip() ;
    }
}
