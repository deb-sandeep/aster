package com.sandy.aster.meds.service.order;

import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.order.PurchaseItem;
import com.sandy.aster.meds.dao.order.PurchaseOrder;

import java.util.List;
import java.util.Map;

/** @param medicines By ID, also deleted ones */
public record PlacedOrder( PurchaseOrder order, List<PurchaseItem> items, Map<Long, Medicine> medicines ) {}
