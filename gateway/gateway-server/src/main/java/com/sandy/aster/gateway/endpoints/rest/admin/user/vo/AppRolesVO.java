package com.sandy.aster.gateway.endpoints.rest.admin.user.vo;

import java.util.List;

public record AppRolesVO( String appId, String name, List<String> roles ) {}
