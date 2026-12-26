package com.sandy.aster.meds.service.regimen;

import com.sandy.aster.core.api.ConflictException;
import com.sandy.aster.core.api.InvalidRequestException;
import com.sandy.aster.core.api.NotFoundException;
import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.regimen.DayPattern;
import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.dao.regimen.repo.RegimenRepo;
import com.sandy.aster.meds.service.medicine.MedicineService;
import com.sandy.aster.meds.service.person.PersonService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RegimenService {

    private static final List<String> WEEKDAYS =
            List.of( "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN" ) ;
    private static final BigDecimal LARGEST_DOSE = new BigDecimal( "1000" ) ;

    private final RegimenRepo regimenRepo ;
    private final PersonService personService ;
    private final MedicineService medicineService ;

    /** Newest first. */
    public List<Regimen> getOfPerson( long personId ) {
        return regimenRepo.findByPersonIdOrderByStartDateDesc( personId ) ;
    }

    public List<Regimen> getOfMedicine( long medicineId ) {
        return regimenRepo.findByMedicineIdOrderByStartDateDesc( medicineId ) ;
    }

    public List<Regimen> getAll() {
        return regimenRepo.findAll() ;
    }

    @Transactional
    public Regimen start( long personId, RegimenDraft draft ) {
        personService.get( personId ) ;
        Regimen regimen = new Regimen() ;
        regimen.setPersonId( personId ) ;
        return save( regimen, draft ) ;
    }

    /** Puts a mistake right, also for the past. */
    @Transactional
    public Regimen correct( long id, RegimenDraft draft ) {
        Regimen regimen = get( id ) ;
        if( regimen.getMedicineId() != draft.medicineId() ) {
            throw new InvalidRequestException( "Another medicine needs an entry of its own" ) ;
        }
        return save( regimen, draft ) ;
    }

    /** Another dose from the draft's first day on. What was taken before stays as it is. */
    @Transactional
    public Regimen changeDose( long id, RegimenDraft draft ) {
        Regimen old = get( id ) ;
        LocalDate from = draft.startDate() ;
        if( from.isBefore( old.getStartDate() ) || !old.isCurrentOrLater( from ) ) {
            throw new InvalidRequestException( "The new dose must begin while the old one lasts" ) ;
        }
        if( from.equals( old.getStartDate() ) ) return correct( id, draft ) ;
        old.setEndDate( from.minusDays( 1 ) ) ;
        regimenRepo.saveAndFlush( old ) ;
        return start( old.getPersonId(), draft ) ;
    }

    @Transactional
    public Regimen stop( long id, LocalDate lastDay ) {
        Regimen regimen = get( id ) ;
        if( lastDay.isBefore( regimen.getStartDate() ) ) {
            throw new InvalidRequestException( "The last day can't be before the first one" ) ;
        }
        regimen.setEndDate( lastDay ) ;
        return regimen ;
    }

    /** For one that was never right. Stock is calculated as if nothing was taken. */
    @Transactional
    public void delete( long id ) {
        regimenRepo.delete( get( id ) ) ;
    }

    private Regimen get( long id ) {
        return regimenRepo.findById( id ).orElseThrow( () -> new NotFoundException( "This entry doesn't exist any more" ) ) ;
    }

    private Regimen save( Regimen regimen, RegimenDraft draft ) {
        Medicine medicine = medicineService.get( draft.medicineId() ) ;
        regimen.setMedicineId( medicine.getId() ) ;
        regimen.setMorning( dose( draft.morning(), medicine ) ) ;
        regimen.setAfternoon( dose( draft.afternoon(), medicine ) ) ;
        regimen.setEvening( dose( draft.evening(), medicine ) ) ;
        regimen.setNight( dose( draft.night(), medicine ) ) ;
        if( regimen.getPerDay().signum() == 0 ) throw new InvalidRequestException( "Enter a dose" ) ;
        setDays( regimen, draft ) ;
        regimen.setNote( draft.note() == null || draft.note().isBlank() ? null : draft.note().strip() ) ;
        checkOverlap( regimen, medicine ) ;
        return regimenRepo.save( regimen ) ;
    }

    private BigDecimal dose( BigDecimal dose, Medicine medicine ) {
        if( dose == null ) return BigDecimal.ZERO ;
        BigDecimal step = medicine.getForm().getSmallestDose() ;
        if( dose.signum() < 0 || dose.compareTo( LARGEST_DOSE ) > 0 || dose.remainder( step ).signum() != 0 ) {
            throw new InvalidRequestException( "A dose of " + medicine.getName() + " must be a multiple of "
                                               + step.toPlainString() + " " + medicine.getForm().getUnit() ) ;
        }
        return dose ;
    }

    private void setDays( Regimen regimen, RegimenDraft draft ) {
        regimen.setDayPattern( draft.dayPattern() ) ;
        regimen.setWeekdays( null ) ;
        regimen.setIntervalDays( null ) ;
        regimen.setMonthDay( null ) ;
        if( draft.dayPattern() == DayPattern.WEEKDAYS ) {
            Set<String> days = draft.weekdays() ;
            if( days == null || days.isEmpty() || !WEEKDAYS.containsAll( days ) ) {
                throw new InvalidRequestException( "Choose the weekdays" ) ;
            }
            regimen.setWeekdays( WEEKDAYS.stream().filter( days::contains ).collect( Collectors.joining( "," ) ) ) ;
        }
        if( draft.dayPattern() == DayPattern.INTERVAL ) {
            Integer interval = draft.intervalDays() ;
            if( interval == null || interval < 2 || interval > 90 ) {
                throw new InvalidRequestException( "Days between doses must be from 2 to 90" ) ;
            }
            regimen.setIntervalDays( interval ) ;
        }
        if( draft.dayPattern() == DayPattern.MONTHLY ) {
            Integer day = draft.monthDay() ;
            if( day == null || day < 1 || day > 31 ) {
                throw new InvalidRequestException( "The day of the month must be from 1 to 31" ) ;
            }
            regimen.setMonthDay( day ) ;
        }
        if( draft.endDate() != null && draft.endDate().isBefore( draft.startDate() ) ) {
            throw new InvalidRequestException( "The last day can't be before the first one" ) ;
        }
        regimen.setStartDate( draft.startDate() ) ;
        regimen.setEndDate( draft.endDate() ) ;
    }

    // Two at a time would be counted twice
    private void checkOverlap( Regimen regimen, Medicine medicine ) {
        for( Regimen other : regimenRepo.findByPersonIdAndMedicineId( regimen.getPersonId(), regimen.getMedicineId() ) ) {
            if( other.getId().equals( regimen.getId() ) ) continue ;
            boolean overlaps = other.isCurrentOrLater( regimen.getStartDate() )
                    && regimen.isCurrentOrLater( other.getStartDate() ) ;
            if( overlaps ) {
                throw new ConflictException( medicine.getName() + " is already taken at that time. Change that dose instead." ) ;
            }
        }
    }
}
