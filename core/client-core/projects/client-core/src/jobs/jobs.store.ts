import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '../components/alerts-display/alert.service' ;
import { choiceColumn, dateColumn, numberColumn, numberOf, SearchHead, startOf, TableView,
         textColumn } from '../components/column-header/table-view' ;
import { JobApiService, JobInfo, JobRun, JobResult, JobRunFilter, JobRunPage } from './job-api.service' ;

const PAGE_SIZE = 25 ;
const REFRESH_MS = 2000 ;
const NO_RUNS:JobRunPage = {
  runs: [],
  page: 0,
  totalPages: 0,
  totalRuns: 0,
} ;

export const RESULT_LABELS:Record<JobResult, string> = {
  RUNNING: 'Running',
  SUCCESS: 'Success',
  FAILURE: 'Failure',
} ;

const labelOf = ( result:string ) => RESULT_LABELS[ result as JobResult ] ;

@Injectable()
export class JobsStore {

  private api = inject( JobApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly jobs = signal<JobInfo[]>( [] ) ;
  readonly runPage = signal<JobRunPage>( NO_RUNS ) ;
  readonly selectedIds = signal<ReadonlySet<number>>( new Set() ) ;

  readonly runs = computed( () => this.runPage().runs ) ;

  readonly jobTable = new TableView<JobInfo>( () => this.jobs(), {
    result: choiceColumn( j => j.lastRun?.result, labelOf ),
    name: textColumn( j => j.name ),
    description: textColumn( j => j.description ),
    schedule: textColumn( j => scheduleOf( j ) ),
    lastRun: dateColumn( j => j.lastRun?.startedAt ),
    nextRun: dateColumn( j => j.nextRun ),
  } ) ;

  readonly runTable = new SearchHead<JobRun>( {
    result: choiceColumn( r => r.result ),
    started: dateColumn( r => r.startedAt ),
    job: choiceColumn( r => r.jobName ),
    duration: numberColumn( durationOf, 'seconds', 1000 ),
    startedBy: textColumn( starterOf ),
    remarks: textColumn( r => r.remarks ),
  }, {
    result: () => Object.entries( RESULT_LABELS ).map( ( [ id, label ] ) => ( {
      id,
      label,
    } ) ),
    job: () => this.jobs().map( j => ( {
      id: j.name,
      label: j.name,
    } ) ),
  }, () => this.goToPage( 0 ) ) ;

  // What the runs on the page were found with. A newer one may be on its way, but
  // whoever deletes all that was found means these.
  private foundWith = signal<JobRunFilter>( {} ) ;
  readonly isFoundFiltered = computed( () => Object.keys( this.foundWith() ).length > 0 ) ;

  // A run in progress can't be deleted
  readonly deletableIds = computed(
    () => this.runs().filter( r => r.result !== 'RUNNING' ).map( r => r.id ) ) ;
  readonly allSelected = computed(
    () => this.deletableIds().length > 0 &&
          this.deletableIds().every( id => this.selectedIds().has( id ) ) ) ;

  private isOpen = false ;
  private timer?:ReturnType<typeof setTimeout> ;
  private lastLoad = 0 ;

  open():Promise<void> {
    this.isOpen = true ;
    return this.load( 0 ) ;
  }

  close() {
    this.isOpen = false ;
    clearTimeout( this.timer ) ;
    this.runTable.close() ;
  }

  goToPage( page:number ):Promise<void> {
    this.selectedIds.set( new Set() ) ;
    return this.load( page ) ;
  }

  /** While a job is running, loads again by itself until it has ended. */
  async load( page = this.runPage().page ):Promise<void> {
    clearTimeout( this.timer ) ;
    const thisLoad = ++this.lastLoad ;
    const filter = this.runFilter() ;
    try {
      const [ jobs, runPage ] = await Promise.all( [
        this.api.getJobs(),
        this.api.searchRuns( filter, this.runTable.sort(), page, PAGE_SIZE ),
      ] ) ;
      // A later request has overtaken this one
      if( thisLoad !== this.lastLoad ) return ;

      // Deleting can empty the last page
      if( runPage.runs.length === 0 && page > 0 ) {
        return this.load( Math.max( runPage.totalPages - 1, 0 ) ) ;
      }
      this.jobs.set( jobs ) ;
      this.runPage.set( runPage ) ;
      this.foundWith.set( filter ) ;
      if( this.isOpen && jobs.some( isRunning ) ) {
        this.timer = setTimeout( () => this.load(), REFRESH_MS ) ;
      }
    }
    catch( e ) {
      if( thisLoad === this.lastLoad ) {
        this.alerts.error( String( e ) ) ;
      }
    }
  }

  async runNow( job:JobInfo ):Promise<void> {
    try {
      await this.api.runNow( job.name ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    await this.load() ;
  }

  toggle( run:JobRun ) {
    this.selectedIds.update( ids => {
      const next = new Set( ids ) ;
      if( !next.delete( run.id ) ) {
        next.add( run.id ) ;
      }
      return next ;
    } ) ;
  }

  toggleAll() {
    this.selectedIds.set( new Set( this.allSelected() ? [] : this.deletableIds() ) ) ;
  }

  deleteSelected():Promise<void> {
    return this.delete( { ids: [ ...this.selectedIds() ] } ) ;
  }

  deleteAllFound():Promise<void> {
    return this.delete( this.foundWith() ) ;
  }

  // Empty if nothing is filtered
  private runFilter():JobRunFilter {
    if( !this.runTable.isFiltered() ) return {} ;
    const { result, started, job, duration, startedBy, remarks } = this.runTable.filters() ;
    return {
      results: result?.choices,
      jobs: job?.choices,
      startedBy: startedBy?.text,
      remarks: remarks?.text,
      from: startOf( started?.from ),
      to: startOf( started?.to, 1 ),
      minMillis: numberOf( duration?.from, 1000 ),
      maxMillis: numberOf( duration?.to, 1000 ),
    } ;
  }

  private async delete( filter:JobRunFilter ):Promise<void> {
    try {
      const count = await this.api.deleteRuns( filter ) ;
      this.alerts.success( `${countRuns( count )} deleted` ) ;
      this.selectedIds.set( new Set() ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    await this.load() ;
  }
}

export function countRuns( n:number ):string {
  return n === 1 ? '1 run' : `${n} runs` ;
}

export function isRunning( job:JobInfo ):boolean {
  return job.lastRun?.result === 'RUNNING' ;
}

export function scheduleOf( job:JobInfo ):string {
  return !job.active ? 'Inactive' : job.schedule ?? 'On request' ;
}

export function starterOf( run:JobRun ):string | null {
  return run.trigger === 'MANUAL' ? run.triggeredBy : 'Schedule' ;
}

export function durationOf( run:JobRun ):number | null {
  return run.endedAt ? Date.parse( run.endedAt ) - Date.parse( run.startedAt ) : null ;
}
