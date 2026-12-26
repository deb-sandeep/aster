package com.sandy.aster.meds.service.composition;

import com.sandy.aster.meds.dao.composition.Chemical;
import com.sandy.aster.meds.dao.composition.Composition;

public record Ingredient( Chemical chemical, Composition part ) {}
