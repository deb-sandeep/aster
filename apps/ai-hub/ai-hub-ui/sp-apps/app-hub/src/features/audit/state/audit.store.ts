import { Injectable, OnDestroy, signal } from '@angular/core' ;
import { choiceColumn, ColumnChoice, dateColumn, numberColumn, numberOf, startOf,
         TableHead, textColumn } from '@aster/client-core' ;
import { Job, JobFilter } from '../../../shared/entities/hub' ;
import { TIER_NAMES } from '../../../shared/entities/words' ;
import { BaseStore } from '../../../shared/state/base.store' ;

// As many as the server sends at once
const PAGE = 100 ;
// Until nothing more is typed
const PAUSE_MS = 300 ;

const STATES:ColumnChoice[] = [ 'WAITING', 'RUNNING', 'DONE', 'CACHED', 'FAILED', 'CANCELLED' ].map( id => ( {
  id,
  label: id === 'CACHED' ? 'from the cache' : id.toLowerCase(),
} ) ) ;

const TIERS:ColumnChoice[] = Object.entries( TIER_NAMES ).map( ( [ id, label ] ) => ( {
  id,
  label,
} ) ) ;

/** The server sorts and filters, since the browser has only the first jobs. */
class JobTable extends TableHead<Job> {

  // Those seen so far, since only an operator may read the list
  private apps = signal<Record<number, string>>( {} ) ;

  constructor( private reload:() => void ) {
    super( {
      id: numberColumn( j => j.id ),
      asked: dateColumn( j => j.createdAt ),
      app: choiceColumn( j => j.appId ),
      root: textColumn( j => j.root ),
      purpose: textColumn( j => j.purpose ),
      ref: textColumn( j => j.ref ),
      model: textColumn( j => j.model ),
      tier: choiceColumn( j => j.tier ),
      state: choiceColumn( j => j.state ),
      attempts: numberColumn( j => j.attempts ),
      took: numberColumn( () => null, 'seconds', 1000 ),
    } ) ;
  }

  choicesOf( column:string ):ColumnChoice[] {
    if( column === 'state' ) return STATES ;
    if( column === 'tier' ) return TIERS ;
    return Object.entries( this.apps() )
                 .map( ( [ id, label ] ) => ( {
                   id,
                   label,
                 } ) )
                 .sort( ( a, b ) => a.label.localeCompare( b.label ) ) ;
  }

  addApps( jobs:Job[] ) {
    this.apps.update( a => ( { ...a, ...Object.fromEntries( jobs.map( j => [ j.appId, j.appName ] ) ) } ) ) ;
  }

  asked():JobFilter {
    const { id, asked, app, root, purpose, ref, model, tier, state, attempts, took } = this.filters() ;
    const sort = this.sort() ;
    return {
      app: app?.choices?.join( ',' ),
      root: root?.text,
      purpose: purpose?.text,
      ref: ref?.text,
      model: model?.text,
      state: state?.choices?.join( ',' ),
      tier: tier?.choices?.join( ',' ),
      from: startOf( asked?.from )?.toISOString(),
      to: startOf( asked?.to, 1 )?.toISOString(),
      minId: whole( id?.from ),
      maxId: whole( id?.to ),
      minAttempts: whole( attempts?.from ),
      maxAttempts: whole( attempts?.to ),
      minTook: whole( took?.from, 1000 ),
      maxTook: whole( took?.to, 1000 ),
      sort: sort?.column.toUpperCase(),
      descending: sort?.descending,
    } ;
  }

  protected override changed() {
    this.reload() ;
  }
}

function whole( entered:string | undefined, scale = 1 ):number | undefined {
  const n = numberOf( entered, scale ) ;
  return n === null ? undefined : Math.round( n ) ;
}

@Injectable()
export class AuditStore extends BaseStore implements OnDestroy {

  readonly jobs = signal<Job[]>( [] ) ;
  readonly hasMore = signal( false ) ;
  readonly isLoading = signal( false ) ;
  readonly table = new JobTable( () => this.loadSoon() ) ;

  private timer:ReturnType<typeof setTimeout> | undefined ;
  private latest = 0 ;

  async load( isMore = false ):Promise<void> {
    clearTimeout( this.timer ) ;
    const request = ++this.latest ;
    this.isLoading.set( true ) ;
    await this.attempt( async () => {
      const found = await this.api.findJobs( {
        ...this.table.asked(),
        offset: isMore ? this.jobs().length : 0,
        count: PAGE,
      } ) ;
      // Something else was asked for in the meantime
      if( request !== this.latest ) return ;
      // Newer jobs move the others down, so some can come twice
      const known = new Set( isMore ? this.jobs().map( j => j.id ) : [] ) ;
      this.jobs.update( jobs => isMore ? [ ...jobs, ...found.filter( j => !known.has( j.id ) ) ] : found ) ;
      this.hasMore.set( found.length === PAGE ) ;
      this.table.addApps( found ) ;
    } ) ;
    if( request === this.latest ) this.isLoading.set( false ) ;
  }

  ngOnDestroy() {
    clearTimeout( this.timer ) ;
  }

  private loadSoon() {
    clearTimeout( this.timer ) ;
    // What is still on its way no longer counts
    this.latest++ ;
    this.isLoading.set( true ) ;
    this.timer = setTimeout( () => this.load(), PAUSE_MS ) ;
  }
}
