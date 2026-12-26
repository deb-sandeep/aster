package com.sandy.aster.gateway.dao.alert;

/** An alert as one user has it. */
public record AlertView( Alert alert, boolean read, boolean pinned ) {}
