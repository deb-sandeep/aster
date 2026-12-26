package com.sandy.aster.meds.endpoints.rest.order.vo;

import com.sandy.aster.meds.dao.medicine.Form;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.medicine.PackType;
import com.sandy.aster.meds.dao.order.OrderKind;
import com.sandy.aster.meds.dao.order.OrderState;
import com.sandy.aster.meds.dao.order.PurchaseOrder;
import com.sandy.aster.meds.service.order.PlacedOrder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** @param items Empty in the list of orders */
public record OrderVO( long id, OrderKind kind, OrderState state, LocalDate orderDate, LocalDate placedOn,
                       LocalDate expectedOn, LocalDate closedOn, LocalDate coversUntil,
                       int discountPercent, List<Item> items ) {

    /**
     * @param packPrice When it was ordered. Null if it wasn't known
     * @param received  Null until it is known
     */
    public record Item( long medicineId, String name, Form form, PackType packType, BigDecimal packSize,
                        BigDecimal packPrice,
                        int ordered, Integer received ) {}

    public OrderVO( PurchaseOrder o, List<Item> items ) {
        this( o.getId(), o.getKind(), o.getState(), o.getOrderDate(), o.getPlacedOn(), o.getExpectedOn(),
              o.getClosedOn(), o.getCoversUntil(), o.getDiscountPercent(), items ) ;
    }

    public static OrderVO of( PlacedOrder placed ) {
        return new OrderVO( placed.order(), placed.items().stream().map( i -> {
            Medicine m = placed.medicines().get( i.getMedicineId() ) ;
            return new Item( m.getId(), m.getName(), m.getForm(), i.getPackType(), i.getPackSize(), i.getPackPrice(),
                             i.getOrderedPacks(), i.getReceivedPacks() ) ;
        } ).toList() ) ;
    }
}
