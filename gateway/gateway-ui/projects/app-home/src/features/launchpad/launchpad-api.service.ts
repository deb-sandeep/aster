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

/** A tile by itself, or an application that has several. */
export interface Entry {
  // Null for a tile by itself. A group has the problem instead of its tiles.
  name:string | null ;
  problem:Problem | null ;
  tiles:Tile[] ;
}

export interface Section {
  section:string ;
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
