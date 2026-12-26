package com.sandy.aster.meds.service.need;

import com.sandy.aster.meds.dao.medicine.Medicine;
import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.service.medicine.MedicineService;
import com.sandy.aster.meds.service.person.PersonService;
import com.sandy.aster.meds.service.regimen.RegimenService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** What is needed in a month if everybody goes on as today. Stock and orders don't matter here. */
@Service
@RequiredArgsConstructor
public class NeedService {

    /** The same for every month, so that the number changes only with the doses. */
    private static final int DAYS = 30 ;

    private final RegimenService regimenService ;
    private final MedicineService medicineService ;
    private final PersonService personService ;
    private final Clock clock ;

    /** By name. Only what somebody takes today. */
    @Transactional( readOnly = true )
    public List<MonthlyNeed> getMonthlyNeeds() {
        LocalDate today = LocalDate.now( clock ) ;
        Map<Long, String> names = personService.getNames() ;
        Map<Long, Medicine> medicines = medicineService.getAllById() ;
        Map<Long, List<Regimen>> regimens = regimenService.getAll().stream()
                .filter( r -> !r.getStartDate().isAfter( today ) && r.isCurrentOrLater( today ) )
                .collect( Collectors.groupingBy( Regimen::getMedicineId ) ) ;
        return regimens.entrySet().stream()
                .map( e -> new MonthlyNeed(
                        medicines.get( e.getKey() ),
                        e.getValue().stream().map( NeedService::perMonth ).reduce( BigDecimal.ZERO, BigDecimal::add ),
                        e.getValue().stream().map( r -> names.get( r.getPersonId() ) ).distinct().sorted().toList() ) )
                .sorted( Comparator.comparing( n -> n.medicine().getName(), String.CASE_INSENSITIVE_ORDER ) )
                .toList() ;
    }

    // On average, if it isn't taken every day
    private static BigDecimal perMonth( Regimen r ) {
        BigDecimal daily = r.getPerDay().multiply( BigDecimal.valueOf( DAYS ) ) ;
        return switch( r.getDayPattern() ) {
            case DAILY -> daily ;
            case WEEKDAYS -> daily.multiply( BigDecimal.valueOf( r.getWeekdays().split( "," ).length ) )
                                  .divide( BigDecimal.valueOf( 7 ), 2, RoundingMode.HALF_UP ) ;
            case INTERVAL -> daily.divide( BigDecimal.valueOf( r.getIntervalDays() ), 2, RoundingMode.HALF_UP ) ;
            case MONTHLY -> r.getPerDay() ;
        } ;
    }
}
