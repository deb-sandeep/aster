package com.sandy.aster.core.job.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Map;

/** @param jobs By job name, so that one setting of one job can be overridden */
@ConfigurationProperties( "aster" )
public record JobsProperties( Map<String, JobConfig> jobs,
                              @DefaultValue( "90" ) int jobHistoryDays ) {

    /**
     * @param type     Simple class name of the AsterJob bean
     * @param schedule Quartz cron expression in the server's time zone. Leave
     *                 out for a job that only runs when asked.
     */
    public record JobConfig( String type, String description,
                             @DefaultValue( "true" ) boolean active,
                             String schedule, Map<String, String> data ) {}

    @Override
    public Map<String, JobConfig> jobs() {
        return jobs == null ? Map.of() : jobs ;
    }
}
