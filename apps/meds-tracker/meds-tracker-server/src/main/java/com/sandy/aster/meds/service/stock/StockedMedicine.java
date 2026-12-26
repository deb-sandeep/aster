package com.sandy.aster.meds.service.stock;

import com.sandy.aster.meds.dao.medicine.Medicine;

public record StockedMedicine( Medicine medicine, Supply supply ) {}
