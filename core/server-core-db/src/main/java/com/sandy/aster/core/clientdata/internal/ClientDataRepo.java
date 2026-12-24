package com.sandy.aster.core.clientdata.internal;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ClientDataRepo extends CrudRepository<ClientData, Integer> {

    Optional<ClientData> findByOwnerIdAndClusterNameAndDataKey(
            long ownerId, String clusterName, String dataKey ) ;

    List<ClientData> findByOwnerIdAndClusterNameOrderByDataKeyAsc( long ownerId, String clusterName ) ;

    /** One statement, so two writers of the same new key can't collide. */
    @Modifying( flushAutomatically = true, clearAutomatically = true )
    @Query( nativeQuery = true, value = """
            INSERT INTO core_client_data
                   ( owner_id, cluster_name, data_key, data_value, created_at, updated_at )
            VALUES ( :ownerId, :clusterName, :dataKey, :dataValue, :now, :now )
            ON DUPLICATE KEY UPDATE
                   data_value = :dataValue,
                   updated_at = :now
            """ )
    void upsert( @Param( "ownerId" ) long ownerId,
                 @Param( "clusterName" ) String clusterName,
                 @Param( "dataKey" ) String dataKey,
                 @Param( "dataValue" ) String dataValue,
                 @Param( "now" ) Instant now ) ;

    /**
     * Entries whose cluster is clusterName or nested under it.
     * descendantPattern is "clusterName." escaped with '!', followed by '%'.
     */
    @Query( """
            SELECT c FROM ClientData c
            WHERE c.ownerId = :ownerId
              AND ( c.clusterName = :clusterName
                    OR c.clusterName LIKE :descendantPattern ESCAPE '!' )
            ORDER BY c.clusterName ASC, c.dataKey ASC
            """ )
    List<ClientData> findSuperCluster( @Param( "ownerId" ) long ownerId,
                                       @Param( "clusterName" ) String clusterName,
                                       @Param( "descendantPattern" ) String descendantPattern ) ;

    @Modifying
    void deleteByOwnerIdAndClusterNameAndDataKey( long ownerId, String clusterName, String dataKey ) ;

    @Modifying
    void deleteByOwnerIdAndClusterName( long ownerId, String clusterName ) ;

    /** Same pattern as findSuperCluster. */
    @Modifying
    @Query( """
            DELETE FROM ClientData c
            WHERE c.ownerId = :ownerId
              AND ( c.clusterName = :clusterName
                    OR c.clusterName LIKE :descendantPattern ESCAPE '!' )
            """ )
    void deleteSuperCluster( @Param( "ownerId" ) long ownerId,
                             @Param( "clusterName" ) String clusterName,
                             @Param( "descendantPattern" ) String descendantPattern ) ;
}
