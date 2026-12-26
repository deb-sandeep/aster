package com.sandy.aster.meds.endpoints.rest.person.vo;

import java.util.List;

/** @param regimens Newest first, also those that ended */
public record PersonVO( long id, String name, List<RegimenVO> regimens ) {}
