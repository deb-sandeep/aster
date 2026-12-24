package com.sandy.aster.gateway.dao.audit.repo;

import com.sandy.aster.gateway.dao.audit.AuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface AuditEntryRepo extends JpaRepository<AuditEntry, Long> {

    @Query( "SELECT e.id FROM AuditEntry e WHERE e.at < :before" )
    List<Long> findOld( Instant before ) ;
}
