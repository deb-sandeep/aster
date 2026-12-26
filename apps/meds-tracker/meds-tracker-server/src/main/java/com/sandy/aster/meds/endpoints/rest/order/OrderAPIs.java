package com.sandy.aster.meds.endpoints.rest.order;

import com.sandy.aster.core.api.AR;
import com.sandy.aster.meds.dao.order.OrderKind;
import com.sandy.aster.meds.endpoints.rest.order.vo.OrderVO;
import com.sandy.aster.meds.endpoints.rest.order.vo.reqres.DiscountReq;
import com.sandy.aster.meds.endpoints.rest.order.vo.reqres.PacksReq;
import com.sandy.aster.meds.endpoints.rest.order.vo.reqres.PlaceReq;
import com.sandy.aster.meds.endpoints.rest.order.vo.reqres.ReceiveReq;
import com.sandy.aster.meds.service.order.OrderService;
import com.sandy.aster.meds.service.order.Plan;
import com.sandy.aster.meds.service.order.Schedule;
import com.sandy.aster.meds.service.settings.OrderSettings;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping( "/Order" )
@RequiredArgsConstructor
public class OrderAPIs {

    private final OrderService orderService ;
    private final OrderSettings settings ;

    @GetMapping
    public ResponseEntity<AR<List<OrderVO>>> getOrders() {
        return AR.success( orderService.getOrders().stream().map( o -> new OrderVO( o, List.of() ) ).toList() ) ;
    }

    @GetMapping( "/{id}" )
    public ResponseEntity<AR<OrderVO>> getOrder( @PathVariable long id ) {
        return AR.success( OrderVO.of( orderService.getOrder( id ) ) ) ;
    }

    @PostMapping( "/{id}/Receive" )
    public ResponseEntity<AR<OrderVO>> receive( @PathVariable long id, @Valid @RequestBody ReceiveReq req ) {
        return AR.success( OrderVO.of( orderService.receive( id, req.day(), req.packs() ) ) ) ;
    }

    @PostMapping( "/{id}/Cancel" )
    public ResponseEntity<AR<OrderVO>> cancel( @PathVariable long id ) {
        return AR.success( OrderVO.of( orderService.cancel( id ) ) ) ;
    }

    /** @param kind MONTHLY or EARLY */
    @GetMapping( "/Plan/{kind}" )
    public ResponseEntity<AR<Plan>> getPlan( @PathVariable OrderKind kind ) {
        return AR.success( orderService.getPlan( kind ) ) ;
    }

    @PutMapping( "/Plan/{kind}/{medicineId}" )
    public ResponseEntity<AR<Plan>> changePacks( @PathVariable OrderKind kind, @PathVariable long medicineId,
                                                 @Valid @RequestBody PacksReq req ) {
        return AR.success( orderService.changePacks( kind, medicineId, req.packs() ) ) ;
    }

    @PutMapping( "/Plan/{kind}/Discount" )
    public ResponseEntity<AR<Plan>> changeDiscount( @PathVariable OrderKind kind, @Valid @RequestBody DiscountReq req ) {
        return AR.success( orderService.changeDiscount( kind, req.discounted() ) ) ;
    }

    @PostMapping( "/Plan/{kind}/Place" )
    public ResponseEntity<AR<OrderVO>> place( @PathVariable OrderKind kind, @Valid @RequestBody PlaceReq req ) {
        return AR.success( OrderVO.of( orderService.place( kind, req.orderDate(), req.packs() ) ) ) ;
    }

    @GetMapping( "/Settings" )
    public ResponseEntity<AR<Schedule>> getSettings() {
        return AR.success( settings.getSchedule() ) ;
    }

    @PutMapping( "/Settings" )
    public ResponseEntity<AR<Schedule>> changeSettings( @RequestBody Schedule schedule ) {
        settings.change( schedule ) ;
        return AR.success( schedule ) ;
    }
}
