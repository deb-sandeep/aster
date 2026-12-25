package com.sandy.aster.gateway.service.launchpad;

import com.sandy.aster.gateway.service.status.Problem;

import java.util.List;

/**
 * What the launchpad shows. A key names an item for good, so that its order and
 * whether it is hidden can be remembered.
 */
public record Launchpad( List<Section> sections ) {

    /** @param column 1 on the left, 2 on the right */
    public record Section( String key, String name, boolean isHidden, int column, List<Entry> entries ) {}

    /**
     * A group, or a tile by itself.
     *
     * @param name    Null for a tile by itself, as is the problem
     * @param problem What all tiles of a group have in common. Null if there is none, or if only some have it
     */
    public record Entry( String key, String name, boolean isHidden, Problem problem, List<Tile> tiles ) {}

    /** @param access An access value for each part that has one. The user needs all of them. */
    public record Tile( String key, String appId, String name, boolean isHidden, String icon, String color,
                        String url, boolean isExternal, List<String> access, Problem problem ) {}
}
