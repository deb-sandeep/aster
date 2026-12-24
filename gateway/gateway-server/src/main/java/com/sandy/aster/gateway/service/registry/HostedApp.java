package com.sandy.aster.gateway.service.registry;

import com.sandy.aster.core.manifest.Manifest;
import com.sandy.aster.gateway.service.access.AccessRules;

import java.nio.file.Path;
import java.util.Optional;

/**
 * An application as it is routed now.
 *
 * @param release Its release folder, not the link to it
 * @param rules   Null for an application that is only static pages
 */
public record HostedApp( Manifest manifest, Path release, AccessRules rules ) {

    public String id() {
        return manifest.id() ;
    }

    public Optional<Manifest.Spa> spa( String spaId ) {
        return manifest.spas().stream().filter( s -> s.id().equals( spaId ) ).findFirst() ;
    }

    public Path spaFolder( String spaId ) {
        return release.resolve( "ui" ).resolve( spaId ) ;
    }
}
