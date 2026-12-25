package com.sandy.aster.gateway.service.registry;

/**
 * Something changed while the gateway was running.
 *
 * @param detail The versions, or what is wrong
 */
public record RegistryEvent( String appId, Kind kind, String detail ) {

    public enum Kind { VERSION, REMOVED, REFUSED }
}
