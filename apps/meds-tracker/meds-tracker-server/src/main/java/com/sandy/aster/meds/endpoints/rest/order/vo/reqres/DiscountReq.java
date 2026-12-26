package com.sandy.aster.meds.endpoints.rest.order.vo.reqres;

import jakarta.validation.constraints.NotNull;

/** @param discounted Whether the order gets the usual discount */
public record DiscountReq( @NotNull Boolean discounted ) {}
