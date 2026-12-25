package com.sandy.aster.gateway.service.log;

/**
 * One entry of a log, with the lines of its stack trace.
 *
 * @param at        As written in the log, in the server's time. Null, as are the
 *                  level and request ID, for lines that belong to an entry before.
 * @param text      The whole entry
 */
public record LogEntry( String at, String level, String requestId, String text ) {}
