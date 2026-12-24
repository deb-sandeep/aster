package com.sandy.aster.gateway.endpoints.rest.session.vo;

import java.util.Set;

public record SessionUserVO( long id, String loginName, String displayName, Set<String> roles ) {}
