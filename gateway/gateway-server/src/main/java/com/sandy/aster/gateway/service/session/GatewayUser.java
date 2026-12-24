package com.sandy.aster.gateway.service.session;

/** @param isAdmin An admin holds every role of every application */
public record GatewayUser( long id, String loginName, String displayName, boolean isAdmin ) {}
