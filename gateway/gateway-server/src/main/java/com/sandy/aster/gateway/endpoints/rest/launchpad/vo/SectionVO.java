package com.sandy.aster.gateway.endpoints.rest.launchpad.vo;

import com.sandy.aster.gateway.service.launchpad.LaunchpadService.Tile;
import com.sandy.aster.gateway.service.status.Problem;

import java.util.List;

public record SectionVO( String section, List<TileVO> tiles ) {

    /** @param problem Null if there is none */
    public record TileVO( String appId, String name, String icon, String color,
                          String url, Problem problem ) {

        TileVO( Tile tile ) {
            this( tile.appId(), tile.spa().name(), tile.spa().icon(), tile.spa().color(),
                  "/apps/" + tile.appId() + "/" + tile.spa().id() + "/", tile.problem() ) ;
        }
    }

    public static SectionVO of( String section, List<Tile> tiles ) {
        return new SectionVO( section, tiles.stream().map( TileVO::new ).toList() ) ;
    }
}
