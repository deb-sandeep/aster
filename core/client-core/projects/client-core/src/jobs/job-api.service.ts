import { Injectable } from '@angular/core' ;
import { ColumnSort } from '../components/column-header/table-view' ;
import { RemoteService } from '../services/remote-service' ;

export type JobResult = 'RUNNING' | 'SUCCESS' | 'FAILURE' ;

export interface JobRun {
  id:number ;
  jobName:string ;
  trigger:'SCHEDULE' | 'MANUAL' ;
  triggeredBy:string | null ;
  startedAt:string ;
  endedAt:string | null ;
  result:JobResult ;
  remarks:string | null ;
  stackTrace:string | null ;
  requestId:string ;
}

export interface JobInfo {
  name:string ;
  description:string | null ;
  active:boolean ;
  // Null for a job that only runs when asked
  schedule:string | null ;
  nextRun:string | null ;
  lastRun:JobRun | null ;
}

export interface JobRunPage {
  runs:JobRun[] ;
  page:number ;
  totalPages:number ;
  totalRuns:number ;
}

/** All parts are optional. Without any, it matches every run. */
export interface JobRunFilter {
  ids?:number[] ;
  jobs?:string[] ;
  results?:string[] ;
  startedBy?:string ;
  remarks?:string ;
  // Started at or after the first, and before the second
  from?:Date | null ;
  to?:Date | null ;
  minMillis?:number | null ;
  maxMillis?:number | null ;
}

/** What the server can sort by. */
export const RUN_SORTS:Record<string, string> = {
  result: 'RESULT',
  started: 'STARTED',
  job: 'JOB',
  duration: 'DURATION',
  startedBy: 'STARTED_BY',
  remarks: 'REMARKS',
} ;

/** The API that server-core adds to every server. */
@Injectable( {
  providedIn: 'root'
} )
export class JobApiService extends RemoteService {

  getJobs():Promise<JobInfo[]> {
    return this.getPromise( '/Job' ) ;
  }

  /** Resolves to the run's ID as soon as it has started. */
  runNow( jobName:string ):Promise<number> {
    return this.postPromise( `/Job/${encodeURIComponent( jobName )}/Run` ) ;
  }

  searchRuns( filter:JobRunFilter, sort:ColumnSort | null, page:number,
              size:number ):Promise<JobRunPage> {
    const params = toParams( filter ) ;
    if( sort ) {
      params.set( 'sort', RUN_SORTS[ sort.column ] ) ;
      params.set( 'descending', String( sort.descending ) ) ;
    }
    params.set( 'page', String( page ) ) ;
    params.set( 'size', String( size ) ) ;
    return this.getPromise( `/Job/Run?${params}` ) ;
  }

  /** Leaves runs in progress alone. Resolves to the number deleted. */
  deleteRuns( filter:JobRunFilter ):Promise<number> {
    return this.deletePromise( `/Job/Run?${toParams( filter )}`, true ) ;
  }
}

function toParams( filter:JobRunFilter ):URLSearchParams {
  const params = new URLSearchParams() ;
  filter.ids?.forEach( id => params.append( 'id', String( id ) ) ) ;
  filter.jobs?.forEach( job => params.append( 'job', job ) ) ;
  filter.results?.forEach( result => params.append( 'result', result ) ) ;
  for( const name of [ 'startedBy', 'remarks' ] as const ) {
    if( filter[ name ]?.trim() ) params.set( name, filter[ name ].trim() ) ;
  }
  for( const name of [ 'from', 'to' ] as const ) {
    if( filter[ name ] ) params.set( name, filter[ name ].toISOString() ) ;
  }
  for( const name of [ 'minMillis', 'maxMillis' ] as const ) {
    if( filter[ name ] != null ) params.set( name, String( filter[ name ] ) ) ;
  }
  return params ;
}
