package com.sandy.aster.meds.endpoints.rest.medicine.vo;

import com.sandy.aster.meds.endpoints.rest.person.vo.RegimenVO;

import java.util.List;

/** @param entries Newest first */
public record MedicineDetailVO( MedicineVO medicine, String composition, String purpose, String mechanism, String notes,
                                boolean formFixed, List<RegimenVO> regimens, List<EntryVO> entries ) {}
