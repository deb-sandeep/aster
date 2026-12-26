package com.sandy.aster.gateway.endpoints.rest.admin.mail.vo;

import com.sandy.aster.gateway.dao.mail.MailKey;

import java.time.Instant;

/** @param revokedAt Null while it can be used */
public record MailKeyVO( long id, String name, Instant createdAt, Instant lastUsedAt, Instant revokedAt ) {

    public MailKeyVO( MailKey k ) {
        this( k.getId(), k.getName(), k.getCreatedAt(), k.getLastUsedAt(), k.getRevokedAt() ) ;
    }
}
