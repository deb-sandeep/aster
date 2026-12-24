package com.sandy.aster.gateway.service.access;

import com.sandy.aster.core.api.NotAllowedException;
import com.sandy.aster.core.api.NotLoggedInException;
import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.core.security.AsterUser;
import com.sandy.aster.core.security.CurrentUser;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.List;
import java.util.Set;

/** Decides who may call which API of one application. */
public class AccessRules {

    private record Rule( List<String> methods, PathPattern pattern, String access ) {}

    private final List<Rule> rules ;
    private final String defaultAccess ;

    /** @throws org.springframework.web.util.pattern.PatternParseException for an invalid path */
    public AccessRules( Manifest.Api api ) {
        this.defaultAccess = api.access() ;
        this.rules = api.rules().stream()
                .map( r -> new Rule( r.methods(),
                                     PathPatternParser.defaultInstance.parse( r.path() ),
                                     r.access() ) )
                .toList() ;
    }

    /**
     * @param path As the application will see it, still encoded
     * @throws NotLoggedInException for a guest, where a login is needed
     * @throws NotAllowedException if the user lacks the role
     */
    public void check( String method, String path, CurrentUser user ) {
        Set<String> roles = user.get().map( AsterUser::roles ).orElse( null ) ;
        if( Access.allows( accessTo( method, path ), roles ) ) return ;
        throw roles == null ? new NotLoggedInException() : new NotAllowedException() ;
    }

    String accessTo( String method, String path ) {
        // Whatever may be read may also be asked about
        String effective = method.equals( "HEAD" ) ? "GET" : method ;
        PathContainer container = PathContainer.parsePath( path ) ;
        return rules.stream()
                .filter( r -> r.methods().isEmpty() || r.methods().contains( effective ) )
                .filter( r -> r.pattern().matches( container ) )
                .map( Rule::access )
                .findFirst().orElse( defaultAccess ) ;
    }
}
