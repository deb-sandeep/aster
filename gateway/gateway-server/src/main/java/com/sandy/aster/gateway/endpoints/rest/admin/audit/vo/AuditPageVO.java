package com.sandy.aster.gateway.endpoints.rest.admin.audit.vo;

import com.sandy.aster.gateway.dao.audit.AuditEntry;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;

public record AuditPageVO( List<EntryVO> entries, int page, int totalPages, long totalEntries ) {

    /** @param loginName Null if it happened without a user */
    public record EntryVO( long id, Instant at, String loginName, String action, String target,
                           String result, String detail ) {

        EntryVO( AuditEntry e ) {
            this( e.getId(), e.getAt(), e.getLoginName(), e.getAction(), e.getTarget(), e.getResult(), e.getDetail() ) ;
        }
    }

    public AuditPageVO( Page<AuditEntry> p ) {
        this( p.getContent().stream().map( EntryVO::new ).toList(), p.getNumber(), p.getTotalPages(), p.getTotalElements() ) ;
    }
}
