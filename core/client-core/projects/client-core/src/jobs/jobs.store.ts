import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '../components/alerts-display/alert.service' ;
import { JobApiService, JobInfo, JobRun, JobRunFilter, JobRunPage } from './job-api.service' ;

const PAGE_SIZE = 25 ;
const REFRESH_MS = 2000 ;
const NO_RUNS:JobRunPage = {
  runs: [],
  page: 0,
  totalPages: 0,
  totalRuns: 0,
} ;

@Injectable()
export class JobsStore {

  private api = inject( JobApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly jobs = signal<JobInfo[]>( [] ) ;
  readonly filter = signal<JobRunFilter>( {} ) ;
  readonly runPage = signal<JobRunPage>( NO_RUNS ) ;
  readonly selectedIds = signal<ReadonlySet<number>>( new Set() ) ;

  readonly runs = computed( () => this.runPage().runs ) ;
  readonly isFiltered = computed( () => Object.values( this.filter() ).some( v => !!v ) ) ;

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
  }

  setFilter( change:JobRunFilter ):Promise<void> {
    this.filter.update( f => ( { ...f, ...change } ) ) ;
    this.selectedIds.set( new Set() ) ;
    return this.load( 0 ) ;
  }

  clearFilter():Promise<void> {
    this.filter.set( {} ) ;
    return this.setFilter( {} ) ;
  }

  goToPage( page:number ):Promise<void> {
    this.selectedIds.set( new Set() ) ;
    return this.load( page ) ;
  }

  /** While a job is running, loads again by itself until it has ended. */
  async load( page = this.runPage().page ):Promise<void> {
    clearTimeout( this.timer ) ;
    const thisLoad = ++this.lastLoad ;
    try {
      const [ jobs, runPage ] = await Promise.all( [
        this.api.getJobs(),
        this.api.searchRuns( this.filter(), page, PAGE_SIZE ),
      ] ) ;
      // A later request has overtaken this one
      if( thisLoad !== this.lastLoad ) return ;

      // Deleting can empty the last page
      if( runPage.runs.length === 0 && page > 0 ) {
        return this.load( Math.max( runPage.totalPages - 1, 0 ) ) ;
      }
      this.jobs.set( jobs ) ;
      this.runPage.set( runPage ) ;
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
    return this.delete( this.filter() ) ;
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
