package com.sandy.aster.meds.service.order;

import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.medicine.repo.MedicineRepo;
import com.sandy.aster.meds.dao.order.OrderKind;
import com.sandy.aster.meds.dao.order.OrderState;
import com.sandy.aster.meds.dao.order.PurchaseItem;
import com.sandy.aster.meds.dao.order.PurchaseOrder;
import com.sandy.aster.meds.dao.order.repo.PurchaseItemRepo;
import com.sandy.aster.meds.dao.order.repo.PurchaseOrderRepo;
import com.sandy.aster.meds.service.settings.OrderSettings;
import com.sandy.aster.meds.service.stock.StockService;
import com.sandy.aster.meds.service.stock.StockedMedicine;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private static final List<OrderState> DONE = List.of( OrderState.PLACED, OrderState.RECEIVED ) ;
    private static final int MOST_PACKS = 999 ;

    private final PurchaseOrderRepo orderRepo ;
    private final PurchaseItemRepo itemRepo ;
    private final MedicineRepo medicineRepo ;
    private final StockService stockService ;
    private final OrderSettings settings ;
    private final Clock clock ;

    /**
     * The order day that has to be dealt with next. One that is over stays until
     * it is ordered, or until the notice for the following one.
     */
    @Transactional( readOnly = true )
    public LocalDate getOrderDate() {
        Schedule schedule = settings.getSchedule() ;
        LocalDate today = LocalDate.now( clock ) ;
        LocalDate next = schedule.nextOrderDay( today ) ;
        LocalDate date = today.isBefore( next.minusDays( schedule.noticeDays() ) ) ? schedule.lastOrderDay( today ) : next ;
        while( orderRepo.existsByKindAndOrderDateAndStateIn( OrderKind.MONTHLY, date, DONE ) ) date = date.plusMonths( 1 ) ;
        return date ;
    }

    @Transactional( readOnly = true )
    public Plan getPlan( OrderKind kind ) {
        LocalDate orderDate = getOrderDate() ;
        Map<Long, Integer> changed = new HashMap<>() ;
        Optional<PurchaseOrder> draft = findDraft( kind, orderDate ) ;
        draft.ifPresent( d -> itemRepo.findByOrderIdOrderById( d.getId() )
                .forEach( i -> changed.put( i.getMedicineId(), i.getOrderedPacks() ) ) ) ;
        OrderPlanner planner = new OrderPlanner( settings.getSchedule(), LocalDate.now( clock ) ) ;
        List<StockedMedicine> medicines = stockService.getAll() ;
        Plan plan = kind == OrderKind.MONTHLY ? planner.monthly( orderDate, medicines, changed )
                                              : planner.early( orderDate, medicines, changed ) ;
        return draft.map( d -> plan.withDiscount( d.getDiscountPercent() ) ).orElse( plan ) ;
    }

    private Optional<PurchaseOrder> findDraft( OrderKind kind, LocalDate orderDate ) {
        return orderRepo.findFirstByKindAndOrderDateAndState( kind, orderDate, OrderState.DRAFT ) ;
    }

    /** Sets the packs by hand. The number that is suggested makes the line follow the stock again. */
    @Transactional
    public Plan changePacks( OrderKind kind, long medicineId, int packs ) {
        if( packs < 0 || packs > MOST_PACKS ) throw new InvalidRequestException( "Packs must be from 0 to " + MOST_PACKS ) ;
        Plan plan = getPlan( kind ) ;
        Plan.Line line = plan.lines().stream().filter( l -> l.medicineId() == medicineId ).findFirst()
                .orElseThrow( () -> new NotFoundException( "This medicine isn't in the order any more" ) ) ;
        PurchaseOrder draft = findDraft( kind, plan.orderDate() ).orElseGet( () -> newOrder( plan ) ) ;
        Optional<PurchaseItem> item = itemRepo.findByOrderIdAndMedicineId( draft.getId(), medicineId ) ;
        if( packs == line.suggested() ) item.ifPresent( itemRepo::delete ) ;
        else itemRepo.save( fill( item.orElseGet( PurchaseItem::new ), draft, line, packs ) ) ;
        itemRepo.flush() ;
        return getPlan( kind ) ;
    }

    /** With the usual discount or without any. */
    @Transactional
    public Plan changeDiscount( OrderKind kind, boolean isDiscounted ) {
        Plan plan = getPlan( kind ) ;
        PurchaseOrder draft = findDraft( kind, plan.orderDate() ).orElseGet( () -> newOrder( plan ) ) ;
        draft.setDiscountPercent( isDiscounted ? Plan.USUAL_DISCOUNT : 0 ) ;
        orderRepo.saveAndFlush( draft ) ;
        return getPlan( kind ) ;
    }

    private PurchaseOrder newOrder( Plan plan ) {
        PurchaseOrder order = new PurchaseOrder() ;
        order.setKind( plan.kind() ) ;
        order.setOrderDate( plan.orderDate() ) ;
        order.setCoversUntil( plan.coversUntil() ) ;
        order.setDiscountPercent( plan.discountPercent() ) ;
        order.setState( OrderState.DRAFT ) ;
        return orderRepo.save( order ) ;
    }

    private PurchaseItem fill( PurchaseItem item, PurchaseOrder order, Plan.Line line, int packs ) {
        item.setOrderId( order.getId() ) ;
        item.setMedicineId( line.medicineId() ) ;
        item.setPackType( line.packType() ) ;
        item.setPackSize( line.packSize() ) ;
        item.setPackPrice( line.packPrice() ) ;
        item.setSuggestedPacks( line.suggested() ) ;
        item.setOrderedPacks( packs ) ;
        return item ;
    }

    /**
     * It has been ordered, exactly as the page showed it.
     *
     * @param expected Packs by medicine, as the user saw them
     */
    @Transactional
    public PlacedOrder place( OrderKind kind, LocalDate orderDate, Map<Long, Integer> expected ) {
        Plan plan = getPlan( kind ) ;
        Map<Long, Integer> packs = plan.linesToBuy().stream()
                .collect( Collectors.toMap( Plan.Line::medicineId, Plan.Line::packs ) ) ;
        if( !plan.orderDate().equals( orderDate ) || !packs.equals( expected ) ) {
            throw new ConflictException( "The order has changed since you opened it. Please look at it again." ) ;
        }
        if( packs.isEmpty() ) throw new ConflictException( "There is nothing to order" ) ;

        PurchaseOrder order = findDraft( kind, orderDate ).orElseGet( () -> newOrder( plan ) ) ;
        itemRepo.deleteAll( itemRepo.findByOrderIdOrderById( order.getId() ) ) ;
        itemRepo.flush() ;
        plan.linesToBuy().forEach( l -> itemRepo.save( fill( new PurchaseItem(), order, l, l.packs() ) ) ) ;
        LocalDate today = LocalDate.now( clock ) ;
        order.setState( OrderState.PLACED ) ;
        order.setPlacedOn( today ) ;
        order.setExpectedOn( settings.getSchedule().arrivalOf( today ) ) ;
        order.setCoversUntil( plan.coversUntil() ) ;
        return getOrder( order.getId() ) ;
    }

    /** @param received Packs by medicine. All medicines of the order must be there, also with 0 */
    @Transactional
    public PlacedOrder receive( long orderId, LocalDate day, Map<Long, Integer> received ) {
        PurchaseOrder order = getPlaced( orderId ) ;
        if( day.isBefore( order.getPlacedOn() ) ) throw new InvalidRequestException( "It can't arrive before it was ordered" ) ;
        for( PurchaseItem item : itemRepo.findByOrderIdOrderById( orderId ) ) {
            Integer packs = received.get( item.getMedicineId() ) ;
            if( packs == null || packs < 0 || packs > MOST_PACKS ) {
                throw new InvalidRequestException( "Enter for each medicine how many packs came" ) ;
            }
            item.setReceivedPacks( packs ) ;
            if( packs > 0 ) stockService.receive( item, day ) ;
        }
        order.setState( OrderState.RECEIVED ) ;
        order.setClosedOn( day ) ;
        return getOrder( orderId ) ;
    }

    @Transactional
    public PlacedOrder cancel( long orderId ) {
        PurchaseOrder order = getPlaced( orderId ) ;
        order.setState( OrderState.CANCELLED ) ;
        order.setClosedOn( LocalDate.now( clock ) ) ;
        return getOrder( orderId ) ;
    }

    private PurchaseOrder getPlaced( long orderId ) {
        PurchaseOrder order = getOrder( orderId ).order() ;
        if( order.getState() != OrderState.PLACED ) throw new ConflictException( "This order is already closed" ) ;
        return order ;
    }

    @Transactional( readOnly = true )
    public PlacedOrder getOrder( long orderId ) {
        PurchaseOrder order = orderRepo.findById( orderId ).filter( o -> o.getState() != OrderState.DRAFT )
                .orElseThrow( () -> new NotFoundException( "Order " + orderId + " not found" ) ) ;
        return withItems( List.of( order ) ).getFirst() ;
    }

    /** All but drafts, the last one that was placed first. */
    public List<PurchaseOrder> getOrders() {
        return orderRepo.findByStateNotOrderByPlacedOnDescIdDesc( OrderState.DRAFT ) ;
    }

    /** As getOrders(), with what was ordered. */
    @Transactional( readOnly = true )
    public List<PlacedOrder> getOrdersWithItems() {
        return withItems( getOrders() ) ;
    }

    private List<PlacedOrder> withItems( List<PurchaseOrder> orders ) {
        Map<Long, List<PurchaseItem>> items = itemRepo
                .findByOrderIdInOrderById( orders.stream().map( PurchaseOrder::getId ).toList() ).stream()
                .collect( Collectors.groupingBy( PurchaseItem::getOrderId ) ) ;
        Set<Long> medicineIds = items.values().stream().flatMap( List::stream )
                .map( PurchaseItem::getMedicineId ).collect( Collectors.toSet() ) ;
        Map<Long, Medicine> medicines = medicineRepo.findAllById( medicineIds ).stream()
                .collect( Collectors.toMap( Medicine::getId, Function.identity() ) ) ;
        return orders.stream()
                .map( o -> new PlacedOrder( o, items.getOrDefault( o.getId(), List.of() ), medicines ) ).toList() ;
    }
}
