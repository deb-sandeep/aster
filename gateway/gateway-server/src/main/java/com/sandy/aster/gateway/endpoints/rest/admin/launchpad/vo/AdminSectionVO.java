package com.sandy.aster.gateway.endpoints.rest.admin.launchpad.vo;

import com.sandy.aster.gateway.service.launchpad.Launchpad;

import java.util.List;

/** @param column 1 on the left, 2 on the right */
public record AdminSectionVO( String key, String name, boolean hidden, int column, List<EntryVO> entries ) {

    /** @param name Null for a tile by itself */
    public record EntryVO( String key, String name, boolean hidden, List<TileVO> tiles ) {

        EntryVO( Launchpad.Entry e ) {
            this( e.key(), e.name(), e.isHidden(), e.tiles().stream().map( TileVO::new ).toList() ) ;
        }
    }

    /** @param access All of these are needed to see it */
    public record TileVO( String key, String name, boolean hidden, String icon, String color, List<String> access ) {

        TileVO( Launchpad.Tile t ) {
            this( t.key(), t.name(), t.isHidden(), t.icon(), t.color(), t.access() ) ;
        }
    }

    public AdminSectionVO( Launchpad.Section s ) {
        this( s.key(), s.name(), s.isHidden(), s.column(), s.entries().stream().map( EntryVO::new ).toList() ) ;
    }
}
