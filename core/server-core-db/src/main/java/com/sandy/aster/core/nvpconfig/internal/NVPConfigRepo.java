package com.sandy.aster.core.nvpconfig.internal;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NVPConfigRepo extends CrudRepository<NVPConfigEntity, Integer> {

    List<NVPConfigEntity> findAllByOrderByGroupNameAscConfigNameAsc() ;

    List<NVPConfigEntity> findByGroupNameOrderByConfigNameAsc( String groupName ) ;

    Optional<NVPConfigEntity> findByGroupNameAndConfigName( String groupName, String configName ) ;

    /** Does nothing if the setting exists, so two creators can't collide. */
    @Modifying
    @Query( nativeQuery = true, value = """
            INSERT INTO core_nvp_config ( group_name, config_name, value, description )
            VALUES ( :groupName, :configName, :value, :description )
            ON DUPLICATE KEY UPDATE id = id
            """ )
    void insertIfMissing( @Param( "groupName" ) String groupName,
                          @Param( "configName" ) String configName,
                          @Param( "value" ) String value,
                          @Param( "description" ) String description ) ;
}
