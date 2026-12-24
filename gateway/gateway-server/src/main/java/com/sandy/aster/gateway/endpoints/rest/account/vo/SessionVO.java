package com.sandy.aster.gateway.endpoints.rest.account.vo;

import com.sandy.aster.gateway.dao.session.UserSession;

import java.time.Instant;

/** @param isCurrent Whether it is the one that asks */
public record SessionVO( long id, String device, String address, Instant createdAt, Instant lastUsedAt,
                         boolean isCurrent ) {

    public SessionVO( UserSession s, boolean isCurrent ) {
        this( s.getId(), s.getDevice(), s.getAddress(), s.getCreatedAt(), s.getLastUsedAt(), isCurrent ) ;
    }
}
