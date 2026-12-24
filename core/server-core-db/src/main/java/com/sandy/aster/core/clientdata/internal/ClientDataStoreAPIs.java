package com.sandy.aster.core.clientdata.internal;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.core.clientdata.ClientDataStore;
import com.sandy.aster.core.clientdata.ClientDataVO;
import com.sandy.aster.core.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * Key/value store for client state. The scope is Shared, or Personal for the
 * current user's own data. Who may write shared data is up to the
 * application's rules in app.json.
 */
@RestController
@RequestMapping( "/ClientDataStore/{scope}" )
@RequiredArgsConstructor
public class ClientDataStoreAPIs {

    private final ClientDataStore store ;
    private final CurrentUser currentUser ;

    @PutMapping( "/{cluster}/{key}" )
    public ResponseEntity<AR<ClientDataVO>> put( @PathVariable String scope,
                                                 @PathVariable String cluster,
                                                 @PathVariable String key,
                                                 @RequestBody JsonNode value ) {
        return AR.success( store.put( owner( scope ), cluster, key, value ) ) ;
    }

    /** The data is null when there is no such entry. */
    @GetMapping( "/{cluster}/{key}" )
    public ResponseEntity<AR<ClientDataVO>> get( @PathVariable String scope,
                                                 @PathVariable String cluster,
                                                 @PathVariable String key ) {
        return AR.success( store.get( owner( scope ), cluster, key ) ) ;
    }

    @GetMapping( "/{cluster}" )
    public ResponseEntity<AR<List<ClientDataVO>>> getCluster( @PathVariable String scope,
                                                              @PathVariable String cluster ) {
        return AR.success( store.getCluster( owner( scope ), cluster ) ) ;
    }

    @GetMapping( "/SuperCluster/{superCluster}" )
    public ResponseEntity<AR<List<ClientDataVO>>> getSuperCluster(
            @PathVariable String scope, @PathVariable String superCluster ) {
        return AR.success( store.getSuperCluster( owner( scope ), superCluster ) ) ;
    }

    /** Succeeds even if there is no such entry, as do the other deletes. */
    @DeleteMapping( "/{cluster}/{key}" )
    public ResponseEntity<AR<String>> delete( @PathVariable String scope,
                                              @PathVariable String cluster,
                                              @PathVariable String key ) {
        store.delete( owner( scope ), cluster, key ) ;
        return AR.success() ;
    }

    @DeleteMapping( "/{cluster}" )
    public ResponseEntity<AR<String>> deleteCluster( @PathVariable String scope,
                                                     @PathVariable String cluster ) {
        store.deleteCluster( owner( scope ), cluster ) ;
        return AR.success() ;
    }

    @DeleteMapping( "/SuperCluster/{superCluster}" )
    public ResponseEntity<AR<String>> deleteSuperCluster( @PathVariable String scope,
                                                          @PathVariable String superCluster ) {
        store.deleteSuperCluster( owner( scope ), superCluster ) ;
        return AR.success() ;
    }

    private long owner( String scope ) {
        return switch( scope ) {
            case "Shared"   -> ClientData.SHARED ;
            case "Personal" -> currentUser.requireLogin().id() ;
            default         -> throw new NotFoundException( "Unknown scope '" + scope + "'" ) ;
        } ;
    }
}
