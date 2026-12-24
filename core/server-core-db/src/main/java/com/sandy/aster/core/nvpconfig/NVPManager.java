package com.sandy.aster.core.nvpconfig;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Direct access to settings. Most code needs only the NVPConfig annotation.
 */
public interface NVPManager {

    List<NVPCfg> getAll() ;

    List<NVPCfg> getGroup( String groupName ) ;

    Optional<NVPCfg> getConfig( String groupName, String configName ) ;

    /** Creates the setting with the default value if it doesn't exist. */
    NVPCfg getConfig( String groupName, String configName, Object defaultValue ) ;

    /**
     * Changes an existing setting. Annotated fields and listeners are updated
     * once the change is committed, never for one that is rolled back.
     *
     * @throws com.sandy.aster.core.api.NotFoundException if it doesn't exist
     * @throws com.sandy.aster.core.api.InvalidRequestException if a field
     *         that uses the setting can't hold the value
     */
    NVPCfg setValue( String groupName, String configName, Object value ) ;

    /** Called after any setting of the group has changed. */
    void addChangeListener( String groupName, Consumer<NVPCfg> listener ) ;

    void removeChangeListener( Consumer<NVPCfg> listener ) ;
}
