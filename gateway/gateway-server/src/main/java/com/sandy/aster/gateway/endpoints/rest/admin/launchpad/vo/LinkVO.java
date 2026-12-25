package com.sandy.aster.gateway.endpoints.rest.admin.launchpad.vo;

import com.sandy.aster.gateway.dao.launchpad.ExternalLink;

/**
 * @param id    Null for a new one
 * @param group Null for a tile by itself
 */
public record LinkVO( Long id, String section, String group, String name, String icon, String color,
                      String url, String access, String healthUrl ) {

    public LinkVO( ExternalLink l ) {
        this( l.getId(), l.getSection(), l.getGroupName(), l.getName(), l.getIcon(), l.getColor(), l.getUrl(), l.getAccess(), l.getHealthUrl() ) ;
    }

    public ExternalLink toLink( Long id ) {
        ExternalLink l = new ExternalLink() ;
        l.setId( id ) ;
        l.setSection( section ) ;
        l.setGroupName( group ) ;
        l.setName( name ) ;
        l.setIcon( icon ) ;
        l.setColor( color ) ;
        l.setUrl( url ) ;
        l.setAccess( access ) ;
        l.setHealthUrl( healthUrl ) ;
        return l ;
    }
}
