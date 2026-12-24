package com.sandy.aster.core.security;

import java.util.Set;

/**
 * @param id    Permanent and never reused, so it is what data refers to
 * @param roles The user's roles in this application
 */
public record AsterUser( long id, String loginName, Set<String> roles ) {}
