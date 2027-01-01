package com.sandy.aster.aihub.service.setup;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * What an operator allows an application.
 *
 * @param models Null for all models of its tiers
 */
public record Bounds( Set<Tier> tiers, List<String> models, BigDecimal dailyBudget, BigDecimal monthlyBudget, boolean mayPin,
                      boolean httpsOnly, int maxWaiting ) {

    public boolean allows( String model, Tier tier ) {
        return tiers.contains( tier ) && ( models == null || models.contains( model ) ) ;
    }
}
