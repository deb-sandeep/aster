package com.sandy.aster.meds.endpoints.rest.chemical.vo;

import java.util.List;

/**
 * @param action    What it does. Null if it isn't known
 * @param mechanism How it acts. Null if it isn't known
 * @param uses      The medicines that contain it, by name
 */
public record ChemicalVO( long id, String name, String action, String mechanism, List<UseVO> uses ) {}
