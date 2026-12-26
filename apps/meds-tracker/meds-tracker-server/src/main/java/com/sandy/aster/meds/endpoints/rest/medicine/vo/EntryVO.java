package com.sandy.aster.meds.endpoints.rest.medicine.vo;

import com.sandy.aster.meds.dao.stock.EntryKind;
import com.sandy.aster.meds.dao.stock.StockEntry;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EntryVO( long id, LocalDate day, EntryKind kind, BigDecimal amount, String note, boolean fromOrder ) {

    public EntryVO( StockEntry e ) {
        this( e.getId(), e.getEntryDate(), e.getKind(), e.getAmount(), e.getNote(), e.getOrderItemId() != null ) ;
    }
}
