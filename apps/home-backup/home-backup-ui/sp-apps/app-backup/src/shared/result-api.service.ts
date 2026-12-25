import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

/** What one run did for one item. The same for every kind of backup. */
export interface BackupResult {
  id:number ;
  item:string ;
  startedAt:string ;
  endedAt:string ;
  success:boolean ;
  bytes:number | null ;
  files:number | null ;
  message:string | null ;
}

/** One run, with a result for each item. */
export interface BackupRun {
  startedAt:string ;
  endedAt:string ;
  success:boolean ;
  bytes:number | null ;
  results:BackupResult[] ;
}

export type ResultKind = 'databases' | 'restore-test' | 'screenshots' ;

@Injectable( {
  providedIn: 'root'
} )
export class ResultApiService extends RemoteService {

  /** Newest first. */
  getResults( kind:ResultKind, count = 50 ):Promise<BackupResult[]> {
    return this.getPromise( `/Result/${kind}?count=${count}` ) ;
  }

  /** Newest first. */
  getRuns( kind:ResultKind, count:number ):Promise<BackupRun[]> {
    return this.getPromise( `/Result/${kind}/Run?count=${count}` ) ;
  }
}
