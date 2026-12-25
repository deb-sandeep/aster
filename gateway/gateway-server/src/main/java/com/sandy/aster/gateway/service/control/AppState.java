package com.sandy.aster.gateway.service.control;

/** See section 5.4 of docs/design.md. */
public enum AppState { STOPPED, STOPPING, STARTING, RUNNING, UNHEALTHY, CRASHING, DOWN, INVALID }
