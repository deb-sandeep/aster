package com.sandy.aster.gateway.endpoints.rest.account.vo;

import com.sandy.aster.gateway.dao.session.UserSession;
import com.sandy.aster.gateway.service.session.DeviceName;

import java.time.Instant;

/** @param isCurrent Whether it is the one that asks */
public record SessionVO( long id, String device, String address, Instant createdAt, Instant lastUsedAt,
                         boolean isCurrent ) {

    public SessionVO( UserSession s, boolean isCurrent ) {
        this( s.getId(), DeviceName.of( s.getDevice() ), s.getAddress(), s.getCreatedAt(), s.getLastUsedAt(), isCurrent ) ;
    }
}
