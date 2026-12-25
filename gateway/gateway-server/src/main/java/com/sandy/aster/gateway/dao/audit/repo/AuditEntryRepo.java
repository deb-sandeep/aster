package com.sandy.aster.gateway.dao.audit.repo;

import com.sandy.aster.gateway.dao.audit.AuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface AuditEntryRepo extends JpaRepository<AuditEntry, Long>,
                                        JpaSpecificationExecutor<AuditEntry> {

    @Query( "SELECT DISTINCT e.action FROM AuditEntry e ORDER BY e.action" )
    List<String> findActions() ;

    @Query( "SELECT e.id FROM AuditEntry e WHERE e.at < :before" )
    List<Long> findOld( Instant before ) ;
}
