package com.sandy.aster.aihub.service.ask;

/** What an application says about a recording. All but the root can be null. */
public record Speech( String root, String hint, String language, String purpose, String ref, String id ) {}
