package com.sandy.aster.meds.service.need;

import com.sandy.aster.meds.dao.medicine.Medicine;

import java.math.BigDecimal;
import java.util.List;

/**
 * What the household takes of a medicine in a month.
 *
 * @param amount  In the unit of the medicine
 * @param takenBy Names of people
 */
public record MonthlyNeed( Medicine medicine, BigDecimal amount, List<String> takenBy ) {}
