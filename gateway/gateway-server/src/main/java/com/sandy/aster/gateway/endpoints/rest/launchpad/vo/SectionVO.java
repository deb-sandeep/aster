package com.sandy.aster.gateway.endpoints.rest.launchpad.vo;

import com.sandy.aster.gateway.service.launchpad.Launchpad;
import com.sandy.aster.gateway.service.status.Problem;

import java.util.List;

public record SectionVO( String section, List<EntryVO> entries ) {

    /** @param name Null for a tile by itself. A group has a name, and its problem instead of its tiles. */
    public record EntryVO( String name, Problem problem, List<TileVO> tiles ) {

        EntryVO( Launchpad.Entry e ) {
            this( e.name(), e.problem(), e.tiles().stream().map( t -> new TileVO( t, e.name() != null ) ).toList() ) ;
        }
    }

    /** @param newTab For other sites. File and screen sharing open an application instead. */
    public record TileVO( String name, String icon, String color, String url, boolean newTab, Problem problem ) {

        TileVO( Launchpad.Tile t, boolean isInGroup ) {
            this( t.name(), t.icon(), t.color(), t.url(), t.isExternal() && t.url().startsWith( "http" ), isInGroup ? null : t.problem() ) ;
        }
    }

    public SectionVO( Launchpad.Section s ) {
        this( s.name(), s.entries().stream().map( EntryVO::new ).toList() ) ;
    }
}
