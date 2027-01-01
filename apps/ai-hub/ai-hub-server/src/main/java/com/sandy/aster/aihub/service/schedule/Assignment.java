package com.sandy.aster.aihub.service.schedule;

import com.sandy.aster.aihub.service.setup.AppSetup.ModelUse;
import com.sandy.aster.aihub.service.setup.CentralSetup.Gateway;
import com.sandy.aster.aihub.service.setup.CentralSetup.Model;
import com.sandy.aster.aihub.service.setup.Tier;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/** One attempt: a job and the model that takes it, with the configuration as it was at that moment. */
final class Assignment {

    final LiveJob job ;
    final int number ;
    final String model ;
    final Model definition ;
    final Gateway gateway ;
    final String apiKey ;
    final ModelUse use ;
    final Tier tier ;
    final String reason ;
    final Instant startedAt ;

    // Set by the worker, and cancelled by others
    volatile CompletableFuture<HttpResponse<String>> exchange ;
    volatile boolean terminated ;

    Assignment( LiveJob job, int number, String model, Model definition, Gateway gateway, String apiKey, ModelUse use, Tier tier,
                String reason, Instant startedAt ) {
        this.job = job ;
        this.number = number ;
        this.model = model ;
        this.definition = definition ;
        this.gateway = gateway ;
        this.apiKey = apiKey ;
        this.use = use ;
        this.tier = tier ;
        this.reason = reason ;
        this.startedAt = startedAt ;
    }

    String modelId() { return definition.modelId() == null ? model : definition.modelId() ; }
}
