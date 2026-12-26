package com.sandy.aster.meds.endpoints.rest.overview.vo;

import com.sandy.aster.meds.endpoints.rest.medicine.vo.MedicineVO;
import com.sandy.aster.meds.endpoints.rest.order.vo.OrderVO;
import com.sandy.aster.meds.service.order.Plan;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * All that the first page shows.
 *
 * @param noticeOn When the next order needs attention
 * @param waiting  Placed orders that haven't arrived
 * @param takenBy  Names of people, by medicine
 */
public record OverviewVO( LocalDate today, int people, int regimens, LocalDate noticeOn, Plan next, Plan early,
                          List<OrderVO> waiting, List<MedicineVO> medicines, Map<Long, List<String>> takenBy ) {}
