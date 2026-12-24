package com.sandy.aster.core.nvpconfig.internal;

import com.sandy.aster.core.nvpconfig.NVPCfg;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table( name = "core_nvp_config" )
public class NVPConfigEntity {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Integer id ;

    private String groupName ;
    private String configName ;
    private String value ;
    private String description ;

    NVPCfg toCfg() {
        return new NVPCfg( groupName, configName, value, description ) ;
    }
}
