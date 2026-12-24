import { Injectable } from '@angular/core' ;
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
  job?:string ;
  result?:string ;
  // Dates as yyyy-mm-dd in the browser's time zone, both included
  from?:string ;
  to?:string ;
}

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

  searchRuns( filter:JobRunFilter, page:number, size:number ):Promise<JobRunPage> {
    const params = toParams( filter ) ;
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
  if( filter.job ) params.set( 'job', filter.job ) ;
  if( filter.result ) params.set( 'result', filter.result ) ;
  if( filter.from ) params.set( 'from', startOfDay( filter.from, 0 ) ) ;
  if( filter.to ) params.set( 'to', startOfDay( filter.to, 1 ) ) ;
  return params ;
}

function startOfDay( date:string, daysLater:number ):string {
  const [ year, month, day ] = date.split( '-' ).map( Number ) ;
  return new Date( year, month - 1, day + daysLater ).toISOString() ;
}
