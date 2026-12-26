package com.sandy.aster.meds.service.stock;

import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.medicine.repo.MedicineRepo;
import com.sandy.aster.meds.dao.order.OrderState;
import com.sandy.aster.meds.dao.order.PurchaseItem;
import com.sandy.aster.meds.dao.order.PurchaseOrder;
import com.sandy.aster.meds.dao.order.repo.PurchaseItemRepo;
import com.sandy.aster.meds.dao.order.repo.PurchaseOrderRepo;
import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.dao.regimen.repo.RegimenRepo;
import com.sandy.aster.meds.dao.stock.EntryKind;
import com.sandy.aster.meds.dao.stock.StockEntry;
import com.sandy.aster.meds.dao.stock.repo.StockEntryRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StockService {

    /** What the database can hold, and more than any household has. */
    private static final BigDecimal MOST = new BigDecimal( "99999" ) ;

    private final MedicineRepo medicineRepo ;
    private final RegimenRepo regimenRepo ;
    private final StockEntryRepo entryRepo ;
    private final PurchaseOrderRepo orderRepo ;
    private final PurchaseItemRepo itemRepo ;
    private final Clock clock ;

    /** All medicines that weren't deleted, by name. */
    @Transactional( readOnly = true )
    public List<StockedMedicine> getAll() {
        return withStock( medicineRepo.findByDeletedAtIsNullOrderByName() ) ;
    }

    @Transactional( readOnly = true )
    public StockedMedicine get( long medicineId ) {
        return withStock( List.of( getMedicine( medicineId ) ) ).getFirst() ;
    }

    private List<StockedMedicine> withStock( List<Medicine> medicines ) {
        LocalDate today = LocalDate.now( clock ) ;
        Map<Long, List<Regimen>> regimens =
                regimenRepo.findAll().stream().collect( Collectors.groupingBy( Regimen::getMedicineId ) ) ;
        Map<Long, List<StockEntry>> entries =
                entryRepo.findAll().stream().collect( Collectors.groupingBy( StockEntry::getMedicineId ) ) ;
        Map<Long, List<Supply.Arrival>> arrivals = getArrivals() ;
        return medicines.stream().map( m -> new StockedMedicine( m, new Supply(
                entries.getOrDefault( m.getId(), List.of() ), regimens.getOrDefault( m.getId(), List.of() ),
                arrivals.getOrDefault( m.getId(), List.of() ), today ) ) ).toList() ;
    }

    private Map<Long, List<Supply.Arrival>> getArrivals() {
        Map<Long, List<Supply.Arrival>> arrivals = new HashMap<>() ;
        for( PurchaseOrder order : orderRepo.findByState( OrderState.PLACED ) ) {
            for( PurchaseItem item : itemRepo.findByOrderIdOrderById( order.getId() ) ) {
                BigDecimal amount = item.getPackSize().multiply( BigDecimal.valueOf( item.getOrderedPacks() ) ) ;
                arrivals.computeIfAbsent( item.getMedicineId(), id -> new ArrayList<>() )
                        .add( new Supply.Arrival( order.getExpectedOn(), amount ) ) ;
            }
        }
        return arrivals ;
    }

    /** Newest first. */
    public List<StockEntry> getEntries( long medicineId ) {
        return entryRepo.findByMedicineIdOrderByEntryDateAscIdAsc( medicineId ).reversed() ;
    }

    /** @param amounts What is there, by medicine */
    @Transactional
    public void count( LocalDate day, Map<Long, BigDecimal> amounts ) {
        amounts.forEach( ( id, amount ) -> {
            if( amount == null || amount.signum() < 0 ) throw new InvalidRequestException( "A count can't be below 0" ) ;
            save( getMedicine( id ), day, EntryKind.COUNT, amount, null, null ) ;
        } ) ;
    }

    /**
     * Adds to what is there, without counting it.
     *
     * @param amounts What came, by medicine
     */
    @Transactional
    public void add( LocalDate day, Map<Long, BigDecimal> amounts ) {
        amounts.forEach( ( id, amount ) -> {
            if( amount == null ) throw new InvalidRequestException( "The amount must be above 0" ) ;
            addEntry( id, day, EntryKind.RECEIVED, amount, null ) ;
        } ) ;
    }

    /** @param amount Only a correction can be below 0. What is returned or thrown away is above 0 here */
    @Transactional
    public void addEntry( long medicineId, LocalDate day, EntryKind kind, BigDecimal amount, String note ) {
        Medicine medicine = getMedicine( medicineId ) ;
        if( kind == EntryKind.COUNT ) {
            count( day, Map.of( medicineId, amount ) ) ;
            return ;
        }
        if( amount.signum() == 0 || amount.signum() < 0 && kind != EntryKind.CORRECTION ) {
            throw new InvalidRequestException( "The amount must be above 0" ) ;
        }
        boolean isRemoval = kind == EntryKind.RETURNED || kind == EntryKind.DISCARDED ;
        if( isRemoval && amount.compareTo( get( medicineId ).supply().left() ) > 0 ) {
            throw new ConflictException( "There isn't that much left of " + medicine.getName() ) ;
        }
        save( medicine, day, kind, isRemoval ? amount.negate() : amount, null, note ) ;
    }

    /** What came with an order. */
    @Transactional
    public void receive( PurchaseItem item, LocalDate day ) {
        BigDecimal amount = item.getPackSize().multiply( BigDecimal.valueOf( item.getReceivedPacks() ) ) ;
        Medicine medicine = medicineRepo.findById( item.getMedicineId() ).orElseThrow() ;
        save( medicine, day, EntryKind.RECEIVED, amount, item.getId(), null ) ;
    }

    @Transactional
    public void deleteEntry( long medicineId, long entryId ) {
        StockEntry entry = entryRepo.findById( entryId ).filter( e -> e.getMedicineId() == medicineId )
                .orElseThrow( () -> new NotFoundException( "This entry doesn't exist any more" ) ) ;
        entryRepo.delete( entry ) ;
    }

    private void save( Medicine medicine, LocalDate day, EntryKind kind, BigDecimal amount, Long itemId, String note ) {
        if( day.isAfter( LocalDate.now( clock ) ) ) throw new InvalidRequestException( "The day can't be in the future" ) ;
        if( amount.abs().compareTo( MOST ) > 0 || amount.stripTrailingZeros().scale() > 2 ) {
            throw new InvalidRequestException( "Not an amount of " + medicine.getName() + ": " + amount.toPlainString() ) ;
        }
        StockEntry entry = new StockEntry() ;
        entry.setMedicineId( medicine.getId() ) ;
        entry.setEntryDate( day ) ;
        entry.setKind( kind ) ;
        entry.setAmount( amount ) ;
        entry.setOrderItemId( itemId ) ;
        entry.setNote( note == null || note.isBlank() ? null : note.strip() ) ;
        entry.setCreatedAt( clock.instant() ) ;
        entryRepo.save( entry ) ;
    }

    private Medicine getMedicine( long id ) {
        return medicineRepo.findById( id ).filter( m -> m.getDeletedAt() == null )
                .orElseThrow( () -> new NotFoundException( "Medicine " + id + " not found" ) ) ;
    }
}
