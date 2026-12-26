package com.sandy.aster.meds.endpoints.rest.medicine.vo;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.medicine.PackType;
import com.sandy.aster.meds.service.stock.StockedMedicine;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A medicine with its stock.
 *
 * @param packPrice In rupees. Null if it isn't known
 * @param left    This morning
 * @param runsOut Null if that is far away, or nobody takes it. With what is on its way
 * @param stockRunsOut        As runsOut, but only with what is really there
 * @param nextArrival         Null if nothing is on its way
 * @param runsOutAfterArrival As runsOut, but for the time after the next delivery. Null if there is none
 * @param inUse   Somebody takes it, or will
 * @param counted If false, nobody has said yet how much there is
 */
public record MedicineVO( long id, String name, Form form, PackType packType,
                          BigDecimal packSize, BigDecimal packPrice, BigDecimal left, BigDecimal onTheWay,
                          LocalDate runsOut, LocalDate stockRunsOut, LocalDate nextArrival, LocalDate runsOutAfterArrival, boolean inUse,
                          boolean counted, LocalDate lastCounted, LocalDate lastReceived ) {

    public MedicineVO( StockedMedicine s ) {
        this( s.medicine().getId(), s.medicine().getName(),
              s.medicine().getForm(), s.medicine().getPackType(), s.medicine().getPackSize(),
              s.medicine().getPackPrice(), s.supply().left(),
              s.supply().onTheWay(), s.supply().runsOut(), s.supply().stockRunsOut(),
              s.supply().nextArrival(), s.supply().runsOutAfterArrival(), s.supply().isInUse(), s.supply().isKnown(),
              s.supply().lastCounted(), s.supply().lastReceived() ) ;
    }
}
