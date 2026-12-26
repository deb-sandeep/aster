package com.sandy.aster.meds.endpoints.rest.medicine.vo;

import com.sandy.aster.meds.endpoints.rest.person.vo.RegimenVO;

import java.util.List;

/**
 * @param composition Empty if it isn't known
 * @param entries     Newest first
 */
public record MedicineDetailVO( MedicineVO medicine, List<IngredientVO> composition, String notes,
                                boolean formFixed, List<RegimenVO> regimens, List<EntryVO> entries ) {}
