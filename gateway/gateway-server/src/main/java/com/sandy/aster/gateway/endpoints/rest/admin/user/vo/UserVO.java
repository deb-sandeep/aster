package com.sandy.aster.gateway.endpoints.rest.admin.user.vo;

import com.sandy.aster.gateway.dao.user.GatewayRole;
import com.sandy.aster.gateway.dao.user.User;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/** @param lastLoginAt Null until the first login */
public record UserVO( long id, String loginName, String displayName, GatewayRole gatewayRole,
                      boolean enabled, boolean mustChangePassword, Instant createdAt, Instant lastLoginAt,
                      Map<String, Set<String>> roles ) {

    public UserVO( User u, Map<String, Set<String>> roles ) {
        this( u.getId(), u.getLoginName(), u.getDisplayName(), u.getGatewayRole(), u.isEnabled(),
              u.isMustChangePassword(), u.getCreatedAt(), u.getLastLoginAt(), roles ) ;
    }
}
