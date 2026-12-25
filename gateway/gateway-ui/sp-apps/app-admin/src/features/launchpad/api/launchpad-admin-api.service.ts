import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export type LinkAccess = 'open' | 'login' | 'role:admin' ;

export interface Item {
  key:string ;
  hidden:boolean ;
}

export interface Tile extends Item {
  name:string ;
  icon:string ;
  color:string ;
  // All of these are needed to see it
  access:string[] ;
}

/** An item in its place. Only sections have a column. */
export interface Arrangement extends Item {
  column?:number ;
}

/** A group, or a tile by itself, which then has the same key. */
export interface Entry extends Item {
  // Null for a tile by itself
  name:string | null ;
  tiles:Tile[] ;
}

export interface Section extends Item {
  name:string ;
  // 1 on the left, 2 on the right
  column:number ;
  entries:Entry[] ;
}

export interface Link {
  // Null for a new one
  id:number | null ;
  section:string ;
  // Null for a tile by itself
  group:string | null ;
  name:string ;
  icon:string ;
  color:string ;
  url:string ;
  access:LinkAccess ;
  healthUrl:string | null ;
}

@Injectable( {
  providedIn: 'root'
} )
export class LaunchpadAdminApiService extends RemoteService {

  getSections():Promise<Section[]> {
    return this.getPromise( '/Admin/Launchpad' ) ;
  }

  /** @param items Every item, in the wanted order */
  arrange( items:Arrangement[] ):Promise<Section[]> {
    return this.putPromise( '/Admin/Launchpad', items, true ) ;
  }

  getLinks():Promise<Link[]> {
    return this.getPromise( '/Admin/Link' ) ;
  }

  saveLink( link:Link ):Promise<Link> {
    return link.id === null ? this.postPromise( '/Admin/Link', link, true )
                            : this.putPromise( `/Admin/Link/${link.id}`, link, true ) ;
  }

  deleteLink( id:number ):Promise<void> {
    return this.deletePromise( `/Admin/Link/${id}`, true ) ;
  }
}
