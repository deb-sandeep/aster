package com.sandy.aster.core.clientdata;

import tools.jackson.databind.JsonNode;

import java.time.Instant;

/** The value is embedded in the response as JSON, not as escaped text. */
public record ClientDataVO( Integer id,
                            String clusterName,
                            String key,
                            JsonNode value,
                            Instant createdAt,
                            Instant updatedAt ) {}
