import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export type Problem = 'DOWN' | 'JOB_FAILED' | 'JOB_OVERDUE' | 'STOPPED' | 'STARTING' ;

export interface Tile {
  name:string ;
  icon:string ;
  color:string ;
  url:string ;
  newTab:boolean ;
  problem:Problem | null ;
}

/** A tile by itself, or a group: an application that has several, or links. */
export interface Entry {
  // Null for a tile by itself
  name:string | null ;
  // Of all tiles of a group. The tiles then have none.
  problem:Problem | null ;
  tiles:Tile[] ;
}

export interface Section {
  section:string ;
  // 1 on the left, 2 on the right
  column:number ;
  entries:Entry[] ;
}

@Injectable( {
  providedIn: 'root'
} )
export class LaunchpadApiService extends RemoteService {

  /** What the current user may open. */
  getSections():Promise<Section[]> {
    return this.getPromise( '/Launchpad' ) ;
  }
}
