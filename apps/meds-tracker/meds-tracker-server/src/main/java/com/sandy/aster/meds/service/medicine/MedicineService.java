package com.sandy.aster.meds.service.medicine;

import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.meds.dao.composition.repo.CompositionRepo;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.medicine.repo.MedicineRepo;
import com.sandy.aster.meds.dao.order.repo.PurchaseItemRepo;
import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.dao.regimen.repo.RegimenRepo;
import com.sandy.aster.meds.dao.stock.repo.StockEntryRepo;
import com.sandy.aster.meds.service.stock.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MedicineService {

    private static final BigDecimal LARGEST_PACK = new BigDecimal( "10000" ) ;
    private static final BigDecimal HIGHEST_PRICE = new BigDecimal( "1000000" ) ;

    private final MedicineRepo medicineRepo ;
    private final RegimenRepo regimenRepo ;
    private final StockEntryRepo entryRepo ;
    private final PurchaseItemRepo itemRepo ;
    private final CompositionRepo compositionRepo ;
    private final StockService stockService ;
    private final Clock clock ;

    /** @param stock What is there today. Null if it wasn't counted */
    @Transactional
    public Medicine add( MedicineDraft draft, BigDecimal stock ) {
        Medicine medicine = save( new Medicine(), draft ) ;
        if( stock != null ) stockService.count( LocalDate.now( clock ), Map.of( medicine.getId(), stock ) ) ;
        return medicine ;
    }

    @Transactional
    public Medicine change( long id, MedicineDraft draft ) {
        Medicine medicine = get( id ) ;
        if( draft.form() != medicine.getForm() && isFormFixed( id ) ) {
            throw new ConflictException( "The form can't change any more: stock, doses and strengths are counted in it" ) ;
        }
        return save( medicine, draft ) ;
    }

    /** Once there is stock, a composition or somebody takes it, its numbers would change their meaning. */
    public boolean isFormFixed( long id ) {
        return entryRepo.existsByMedicineId( id ) || regimenRepo.existsByMedicineId( id )
                || itemRepo.existsByMedicineId( id ) || compositionRepo.existsByMedicineId( id ) ;
    }

    private Medicine save( Medicine medicine, MedicineDraft draft ) {
        String name = draft.name().strip() ;
        if( draft.packSize().signum() <= 0 || draft.packSize().compareTo( LARGEST_PACK ) > 0
                || draft.packSize().stripTrailingZeros().scale() > 0 ) {
            throw new InvalidRequestException( "The pack size must be a whole number from 1 to 10000" ) ;
        }
        BigDecimal price = draft.packPrice() ;
        if( price != null && ( price.signum() <= 0 || price.compareTo( HIGHEST_PRICE ) > 0
                || price.stripTrailingZeros().scale() > 2 ) ) {
            throw new InvalidRequestException( "The price must be above 0, with up to 2 decimals" ) ;
        }
        boolean isTaken = medicineRepo.findByDeletedAtIsNullOrderByName().stream()
                .anyMatch( m -> !m.getId().equals( medicine.getId() ) && m.getName().equalsIgnoreCase( name )
                             && m.getForm() == draft.form() ) ;
        if( isTaken ) throw new ConflictException( "This medicine is already there" ) ;
        medicine.setName( name ) ;
        medicine.setForm( draft.form() ) ;
        medicine.setPackType( draft.packType() ) ;
        medicine.setPackSize( draft.packSize() ) ;
        medicine.setPackPrice( price ) ;
        medicine.setNotes( clean( draft.notes() ) ) ;
        return medicineRepo.save( medicine ) ;
    }

    /** With its stock. Older doses and orders still name it. */
    @Transactional
    public void delete( long id ) {
        Medicine medicine = get( id ) ;
        LocalDate today = LocalDate.now( clock ) ;
        List<Regimen> regimens = regimenRepo.findByMedicineIdOrderByStartDateDesc( id ) ;
        if( regimens.stream().anyMatch( r -> r.isCurrentOrLater( today ) ) ) {
            throw new ConflictException( "Somebody takes " + medicine.getName() + ". Stop it there first." ) ;
        }
        if( regimens.isEmpty() && !itemRepo.existsByMedicineId( id ) ) medicineRepo.delete( medicine ) ;
        else medicine.setDeletedAt( clock.instant() ) ;
    }

    public Medicine get( long id ) {
        return medicineRepo.findById( id ).filter( m -> m.getDeletedAt() == null )
                .orElseThrow( () -> new NotFoundException( "Medicine " + id + " not found" ) ) ;
    }

    /** Also deleted ones, by ID. */
    public Map<Long, Medicine> getAllById() {
        return medicineRepo.findAll().stream().collect( Collectors.toMap( Medicine::getId, Function.identity() ) ) ;
    }

    private static String clean( String text ) {
        return text == null || text.isBlank() ? null : text.strip() ;
    }
}
