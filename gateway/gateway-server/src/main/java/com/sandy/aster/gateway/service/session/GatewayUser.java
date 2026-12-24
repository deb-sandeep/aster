package com.sandy.aster.gateway.service.session;

import java.util.Map;
import java.util.Set;

/**
 * Who makes a request.
 *
 * @param isAdmin            An admin holds every role of every application
 * @param mustChangePassword Until then, treated as a guest
 * @param roles              Granted roles, by application ID
 */
public record GatewayUser( long id, String loginName, String displayName, boolean isAdmin,
                           boolean mustChangePassword, Map<String, Set<String>> roles ) {}
