package com.sandy.aster.core.clientdata;

import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.clientdata.internal.ClientData;
import com.sandy.aster.core.clientdata.internal.ClientDataRepo;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Stores arbitrary JSON for clients, by owner, cluster and key. Cluster names
 * form a hierarchy with '.', and are compared without regard to case. An
 * owner of 0 means shared; otherwise it is a user ID.
 */
@Transactional
public class ClientDataStore {

    private static final int MAX_CLUSTER_NAME_LENGTH = 256 ;
    private static final int MAX_KEY_LENGTH          = 128 ;
    private static final int MAX_VALUE_BYTES         = 256 * 1024 ;

    // Part of the API's paths, so it can't be a cluster
    private static final String RESERVED_NAME = "SuperCluster" ;

    private final ClientDataRepo repo ;
    private final ObjectMapper mapper ;

    public ClientDataStore( ClientDataRepo repo, ObjectMapper mapper ) {
        this.repo = repo ;
        this.mapper = mapper ;
    }

    /** Creates or overwrites. The last of two concurrent writes wins. */
    public ClientDataVO put( long ownerId, String cluster, String key, JsonNode value ) {
        checkCluster( cluster ) ;
        checkName( "key", key, MAX_KEY_LENGTH ) ;
        if( value == null || value.isNull() || value.isMissingNode() ) {
            throw new InvalidRequestException( "A value is required" ) ;
        }

        String text = mapper.writeValueAsString( value ) ;
        if( text.getBytes( StandardCharsets.UTF_8 ).length > MAX_VALUE_BYTES ) {
            throw new InvalidRequestException( "The value is larger than 256 KB" ) ;
        }

        repo.upsert( ownerId, cluster, key, text, Instant.now() ) ;
        return repo.findByOwnerIdAndClusterNameAndDataKey( ownerId, cluster, key )
                   .map( this::toVO ).orElseThrow() ;
    }

    /** Null if there is no such entry. */
    @Transactional( readOnly = true )
    public ClientDataVO get( long ownerId, String cluster, String key ) {
        checkCluster( cluster ) ;
        checkName( "key", key, MAX_KEY_LENGTH ) ;
        return repo.findByOwnerIdAndClusterNameAndDataKey( ownerId, cluster, key )
                   .map( this::toVO ).orElse( null ) ;
    }

    @Transactional( readOnly = true )
    public List<ClientDataVO> getCluster( long ownerId, String cluster ) {
        checkCluster( cluster ) ;
        return repo.findByOwnerIdAndClusterNameOrderByDataKeyAsc( ownerId, cluster ).stream()
                   .map( this::toVO ).toList() ;
    }

    /** "a.b" covers a.b and a.b.c, but not a.bus. */
    @Transactional( readOnly = true )
    public List<ClientDataVO> getSuperCluster( long ownerId, String superCluster ) {
        checkCluster( superCluster ) ;
        return repo.findSuperCluster( ownerId, superCluster, descendantPattern( superCluster ) )
                   .stream().map( this::toVO ).toList() ;
    }

    public void delete( long ownerId, String cluster, String key ) {
        checkCluster( cluster ) ;
        checkName( "key", key, MAX_KEY_LENGTH ) ;
        repo.deleteByOwnerIdAndClusterNameAndDataKey( ownerId, cluster, key ) ;
    }

    public void deleteCluster( long ownerId, String cluster ) {
        checkCluster( cluster ) ;
        repo.deleteByOwnerIdAndClusterName( ownerId, cluster ) ;
    }

    public void deleteSuperCluster( long ownerId, String superCluster ) {
        checkCluster( superCluster ) ;
        repo.deleteSuperCluster( ownerId, superCluster, descendantPattern( superCluster ) ) ;
    }

    private void checkCluster( String cluster ) {
        checkName( "cluster name", cluster, MAX_CLUSTER_NAME_LENGTH ) ;
        if( RESERVED_NAME.equalsIgnoreCase( cluster ) ) {
            throw new InvalidRequestException( "'" + RESERVED_NAME + "' is a reserved name" ) ;
        }
        // Would match far more, or nothing, in a delete of nested clusters
        if( cluster.startsWith( "." ) || cluster.endsWith( "." ) ) {
            throw new InvalidRequestException( "A cluster name can't start or end with '.'" ) ;
        }
    }

    private void checkName( String what, String name, int maxLength ) {
        if( name == null || name.isBlank() ) {
            throw new InvalidRequestException( "A " + what + " is required" ) ;
        }
        if( name.length() > maxLength ) {
            throw new InvalidRequestException(
                    "The " + what + " is longer than " + maxLength + " characters" ) ;
        }
        if( name.contains( "/" ) ) {
            throw new InvalidRequestException( "The " + what + " can't contain '/'" ) ;
        }
    }

    private String descendantPattern( String cluster ) {
        return cluster.replace( "!", "!!" ).replace( "%", "!%" ).replace( "_", "!_" ) + ".%" ;
    }

    private ClientDataVO toVO( ClientData c ) {
        return new ClientDataVO( c.getId(), c.getClusterName(), c.getDataKey(),
                                 mapper.readTree( c.getDataValue() ),
                                 c.getCreatedAt(), c.getUpdatedAt() ) ;
    }
}
