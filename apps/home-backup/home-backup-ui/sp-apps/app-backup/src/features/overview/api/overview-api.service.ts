import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export type BackupState = 'OK' | 'FAILED' | 'STALE' | 'NEVER' | 'WAITING' | 'NOT_CONFIGURED' ;

export interface KindOverview {
  // Also the path of its page
  id:string ;
  name:string ;
  status:{
    state:BackupState ;
    headline:string ;
    lastSuccess:string | null ;
    bytes:number | null ;
  } ;
  // Null if its job isn't active
  nextRun:string | null ;
}

@Injectable( {
  providedIn: 'root'
} )
export class OverviewApiService extends RemoteService {

  getOverview():Promise<KindOverview[]> {
    return this.getPromise( '/Overview' ) ;
  }
}
