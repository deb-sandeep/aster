package com.sandy.aster.aihub.service.schedule;

import com.sandy.aster.aihub.service.provider.Answer;
import com.sandy.aster.aihub.service.provider.CallFailedException;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;

/**
 * How an attempt ended.
 *
 * @param failure Null if it was good
 * @param usage   Null if not known
 * @param json    The reply as the schema wants it. Null without a schema
 */
record Outcome( Answer answer, JsonNode json, CallFailedException failure, Answer.Usage usage, BigDecimal cost, String costSource,
                long elapsedMs ) {}
