import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export type Problem = 'DOWN' | 'JOB_FAILED' | 'JOB_OVERDUE' ;

export interface Tile {
  appId:string ;
  name:string ;
  icon:string ;
  color:string ;
  url:string ;
  problem:Problem | null ;
}

export interface Section {
  section:string ;
  tiles:Tile[] ;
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
