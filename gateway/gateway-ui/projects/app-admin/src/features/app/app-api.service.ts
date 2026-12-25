import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export type AppState = 'STOPPED' | 'STOPPING' | 'STARTING' | 'RUNNING' | 'UNHEALTHY' |
                       'CRASHING' | 'DOWN' | 'INVALID' ;
export type AppAction = 'Start' | 'Stop' | 'Restart' ;

export interface Job {
  name:string ;
  overall:string ;
  headline:string ;
  lastStart:string | null ;
  lastEnd:string | null ;
  nextRun:string | null ;
  problem:'JOB_FAILED' | 'JOB_OVERDUE' | null ;
}

/** An application, or the gateway itself. */
export interface App {
  id:string ;
  name:string ;
  version:string | null ;
  // Null if it has no server
  state:AppState | null ;
  // Why the current release isn't in use
  manifestProblem:string | null ;
  canControl:boolean ;
  pid:number | null ;
  uptimeSeconds:number | null ;
  memoryMb:number | null ;
  lastExit:{
    reason:string ;
    at:string | null ;
  } | null ;
  jobs:Job[] ;
}

@Injectable( {
  providedIn: 'root'
} )
export class AppApiService extends RemoteService {

  /** The gateway first. */
  getApps():Promise<App[]> {
    return this.getPromise( '/Admin/App' ) ;
  }

  /** Answers before it is done, with the state on the way. */
  perform( id:string, action:AppAction ):Promise<App> {
    return this.postPromise( `/Admin/App/${id}/${action}` ) ;
  }
}
