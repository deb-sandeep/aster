package com.sandy.aster.meds.endpoints.rest.overview;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.meds.dao.order.OrderKind;
import com.sandy.aster.meds.dao.order.OrderState;
import com.sandy.aster.meds.dao.regimen.Regimen;
import com.sandy.aster.meds.endpoints.rest.medicine.vo.MedicineVO;
import com.sandy.aster.meds.endpoints.rest.order.vo.OrderVO;
import com.sandy.aster.meds.endpoints.rest.overview.vo.OverviewVO;
import com.sandy.aster.meds.service.order.OrderService;
import com.sandy.aster.meds.service.order.Plan;
import com.sandy.aster.meds.service.person.PersonService;
import com.sandy.aster.meds.service.regimen.RegimenService;
import com.sandy.aster.meds.service.settings.OrderSettings;
import com.sandy.aster.meds.service.stock.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping( "/Overview" )
@RequiredArgsConstructor
public class OverviewAPIs {

    private final OrderService orderService ;
    private final StockService stockService ;
    private final RegimenService regimenService ;
    private final PersonService personService ;
    private final OrderSettings settings ;
    private final Clock clock ;

    @GetMapping
    public ResponseEntity<AR<OverviewVO>> getOverview() {
        LocalDate today = LocalDate.now( clock ) ;
        Map<Long, String> names = personService.getNames() ;
        List<Regimen> regimens = regimenService.getAll() ;
        Map<Long, List<String>> takenBy = regimens.stream().filter( r -> r.isCurrentOrLater( today ) )
                .collect( Collectors.groupingBy( Regimen::getMedicineId, Collectors.mapping(
                        r -> names.get( r.getPersonId() ),
                        Collectors.collectingAndThen( Collectors.toList(), l -> l.stream().distinct().sorted().toList() ) ) ) ) ;
        Plan next = orderService.getPlan( OrderKind.MONTHLY ) ;
        List<OrderVO> waiting = orderService.getOrders().stream().filter( o -> o.getState() == OrderState.PLACED )
                .map( o -> OrderVO.of( orderService.getOrder( o.getId() ) ) ).toList() ;
        return AR.success( new OverviewVO(
                today, personService.getAll().size(), regimens.size(),
                next.orderDate().minusDays( settings.getSchedule().noticeDays() ), next,
                orderService.getPlan( OrderKind.EARLY ), waiting,
                stockService.getAll().stream().map( MedicineVO::new ).toList(), takenBy ) ) ;
    }
}
