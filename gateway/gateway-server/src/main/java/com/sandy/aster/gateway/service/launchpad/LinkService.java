package com.sandy.aster.gateway.service.launchpad;

import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.gateway.dao.launchpad.ExternalLink;
import com.sandy.aster.gateway.dao.launchpad.repo.ExternalLinkRepo;
import com.sandy.aster.gateway.service.access.Access;
import com.sandy.aster.gateway.service.audit.AuditService;
import com.sandy.aster.gateway.service.session.UserRoles;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Tiles for what isn't one of Aster's applications. */
@Service
@RequiredArgsConstructor
public class LinkService {

    // Not every scheme: a link to 'javascript:' would run with the rights of whoever clicks it
    private static final Set<String> SCHEMES = Set.of( "http", "https", "smb", "vnc" ) ;
    private static final Set<String> CHECKED = Set.of( "http", "https" ) ;
    private static final Set<String> ACCESS = Set.of( Access.OPEN, Access.LOGIN, Access.ROLE + UserRoles.ADMIN ) ;
    private static final int MAX_NAME = 40 ;
    private static final int MAX_URL = 512 ;
    private static final Duration TIMEOUT = Duration.ofSeconds( 5 ) ;

    private final ExternalLinkRepo repo ;
    private final AuditService audit ;

    private final HttpClient client = HttpClient.newBuilder()
            .version( HttpClient.Version.HTTP_1_1 ).connectTimeout( TIMEOUT ).build() ;
    // By health address, so that a changed one is unknown again
    private final Map<String, Boolean> isUp = new ConcurrentHashMap<>() ;

    public List<ExternalLink> getAll() {
        return repo.findAllByOrderByName() ;
    }

    /** @param link Without an ID to add it */
    @Transactional
    public ExternalLink save( ExternalLink link ) {
        link.setSection( checkName( link.getSection(), "section" ) ) ;
        boolean isGrouped = link.getGroupName() != null && !link.getGroupName().isBlank() ;
        link.setGroupName( isGrouped ? checkName( link.getGroupName(), "group" ) : null ) ;
        link.setName( checkName( link.getName(), "name" ) ) ;
        if( link.getIcon() == null || !link.getIcon().matches( "[a-z0-9-]{1,64}" ) ) {
            throw new InvalidRequestException( "The icon must be the name of a Bootstrap icon" ) ;
        }
        if( link.getColor() == null || !link.getColor().matches( "#[0-9a-fA-F]{6}" ) ) {
            throw new InvalidRequestException( "The colour must look like #c7f3fd" ) ;
        }
        if( !ACCESS.contains( link.getAccess() ) ) throw new InvalidRequestException( "Unknown access" ) ;
        link.setUrl( checkUrl( link.getUrl(), SCHEMES ) ) ;
        boolean isChecked = link.getHealthUrl() != null && !link.getHealthUrl().isBlank() ;
        link.setHealthUrl( isChecked ? checkUrl( link.getHealthUrl(), CHECKED ) : null ) ;

        boolean isNew = link.getId() == null ;
        if( !isNew ) find( link.getId() ) ;
        ExternalLink saved = repo.save( link ) ;
        audit.record( isNew ? "LINK_ADDED" : "LINK_CHANGED", saved.getName(), saved.getUrl() ) ;
        return saved ;
    }

    @Transactional
    public void delete( long id ) {
        ExternalLink link = find( id ) ;
        repo.delete( link ) ;
        audit.record( "LINK_DELETED", link.getName(), link.getUrl() ) ;
    }

    private ExternalLink find( long id ) {
        return repo.findById( id ).orElseThrow( () -> new NotFoundException( "Link " + id + " not found" ) ) ;
    }

    private String checkName( String name, String what ) {
        if( name == null || name.isBlank() || name.strip().length() > MAX_NAME ) {
            throw new InvalidRequestException( "The " + what + " needs 1 to " + MAX_NAME + " characters" ) ;
        }
        return name.strip() ;
    }

    private String checkUrl( String text, Set<String> schemes ) {
        try {
            URI uri = new URI( text == null ? "" : text.strip() ) ;
            if( uri.getScheme() != null && schemes.contains( uri.getScheme().toLowerCase() ) &&
                uri.getHost() != null && uri.getUserInfo() == null && uri.toString().length() <= MAX_URL ) {
                return uri.toString() ;
            }
        }
        catch( URISyntaxException e ) {
            // Refused below
        }
        throw new InvalidRequestException( "An address must begin with " + String.join( " or ", schemes.stream().sorted().toList() ) +
                                           " and name a server, without a password" ) ;
    }

    // ---------------- Health -------------------------------------------------

    /** False as long as it isn't known. */
    public boolean isDown( ExternalLink link ) {
        return link.getHealthUrl() != null && Boolean.FALSE.equals( isUp.get( link.getHealthUrl() ) ) ;
    }

    @Scheduled( fixedDelay = 60_000, initialDelay = 5_000 )
    public void checkAll() {
        List<String> urls = repo.findAll().stream().map( ExternalLink::getHealthUrl ).filter( Objects::nonNull ).distinct().toList() ;
        isUp.keySet().retainAll( urls ) ;
        CompletableFuture.allOf( urls.stream().map( this::check ).toArray( CompletableFuture[]::new ) ).join() ;
    }

    private CompletableFuture<Void> check( String url ) {
        HttpRequest request = HttpRequest.newBuilder( URI.create( url ) ).timeout( TIMEOUT ).build() ;
        // One that asks for a login is up too
        return client.sendAsync( request, HttpResponse.BodyHandlers.discarding() )
                     .handle( ( response, error ) -> error == null && response.statusCode() < 500 )
                     .thenAccept( ok -> isUp.put( url, ok ) ) ;
    }
}
