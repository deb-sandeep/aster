import { Injectable, OnDestroy, signal } from '@angular/core' ;
import { choiceColumn, ColumnChoice, dateColumn, numberColumn, numberOf, startOf,
         textColumn } from '@aster/client-core' ;
import { DeleteChoice } from '../../../shared/components/paged-list/list-tools.component' ;
import { EventFilter, HubEvent, Job, JobFilter } from '../../../shared/entities/hub' ;
import { actionText, count, TIER_NAMES } from '../../../shared/entities/words' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { PagedList } from '../../../shared/state/paged-list' ;

const STATES:ColumnChoice[] = [ 'WAITING', 'RUNNING', 'DONE', 'CACHED', 'FAILED', 'CANCELLED' ].map( id => ( {
  id,
  label: id === 'CACHED' ? 'from the cache' : id.toLowerCase(),
} ) ) ;

const TIERS:ColumnChoice[] = Object.entries( TIER_NAMES ).map( ( [ id, label ] ) => ( {
  id,
  label,
} ) ) ;

function whole( entered:string | undefined, scale = 1 ):number | undefined {
  const n = numberOf( entered, scale ) ;
  return n === null ? undefined : Math.round( n ) ;
}

/** The jobs, and what people did. */
@Injectable()
export class AuditStore extends BaseStore implements OnDestroy {

  private apps = signal<ColumnChoice[]>( [] ) ;
  private people = signal<ColumnChoice[]>( [] ) ;
  private actions = signal<ColumnChoice[]>( [] ) ;

  readonly jobs = new PagedList<Job>( {
    columns: {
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
    },
    choices: {
      app: () => this.apps(),
      tier: () => TIERS,
      state: () => STATES,
    },
    fetch: query => this.result( () => this.api.findJobs( { ...this.jobFilter(), ...query } ) ),
    canDelete: j => j.state !== 'WAITING' && j.state !== 'RUNNING',
  } ) ;

  readonly events = new PagedList<HubEvent>( {
    columns: {
      at: dateColumn( e => e.at ),
      by: choiceColumn( e => e.loginName ),
      action: choiceColumn( e => e.action ),
      target: textColumn( e => e.target ),
      detail: textColumn( e => e.detail ),
    },
    choices: {
      by: () => this.people(),
      action: () => this.actions(),
    },
    fetch: query => this.result( () => this.api.findEvents( { ...this.eventFilter(), ...query } ) ),
  } ) ;

  async loadJobs():Promise<void> {
    await Promise.all( [
      this.jobs.load(),
      this.attempt( async () => {
        const apps = await this.api.getAppNames() ;
        this.apps.set( apps.map( a => ( {
          id: String( a.id ),
          label: a.name,
        } ) ) ) ;
      } ),
    ] ) ;
  }

  async loadEvents():Promise<void> {
    await Promise.all( [
      this.events.load(),
      this.attempt( async () => {
        const { people, actions } = await this.api.getEventChoices() ;
        this.people.set( people.map( id => ( {
          id,
          label: id,
        } ) ) ) ;
        this.actions.set( actions.map( id => ( {
          id,
          label: actionText( id ),
        } ) ) ) ;
      } ),
    ] ) ;
  }

  async deleteJobs( choice:DeleteChoice ):Promise<void> {
    const { selected, search, lastId } = this.jobs ;
    const filter = this.jobFilter() ;
    await this.attempt( async () => {
      // Nothing that came after the list was loaded
      const done = await this.api.deleteJobs( choice === 'selected' ? { ids: [ ...selected() ].join( ',' ) } : {
        ...filter,
        search: search().trim(),
        maxId: Math.min( filter.maxId ?? lastId(), lastId() ),
      } ) ;
      if( done.problem ) throw new Error( done.problem ) ;
      this.alerts.success( done.active ? `${count( done.done )} of ${count( done.total )} jobs are deleted. The rest follows, and the page Storage shows how far it is`
                                       : `Deleted: ${count( done.done )} ${done.done === 1 ? 'job' : 'jobs'}` ) ;
    } ) ;
    await this.jobs.load() ;
  }

  async deleteEvents( choice:DeleteChoice ):Promise<void> {
    const { selected, search, lastId } = this.events ;
    await this.attempt( async () => {
      const deleted = await this.api.deleteEvents( choice === 'selected' ? { ids: [ ...selected() ].join( ',' ) } : {
        ...this.eventFilter(),
        search: search().trim(),
        maxId: lastId(),
      } ) ;
      this.alerts.success( `Deleted: ${count( deleted )} ${deleted === 1 ? 'user action' : 'user actions'}` ) ;
    } ) ;
    await this.loadEvents() ;
  }

  ngOnDestroy() {
    this.jobs.close() ;
    this.events.close() ;
  }

  private async result<T>( call:() => Promise<T> ):Promise<T | null> {
    let found:T | null = null ;
    await this.attempt( async () => {
      found = await call() ;
    } ) ;
    return found ;
  }

  private jobFilter():JobFilter {
    const { id, asked, app, root, purpose, ref, model, tier, state, attempts, took } = this.jobs.table.filters() ;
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
    } ;
  }

  private eventFilter():EventFilter {
    const { at, by, action, target, detail } = this.events.table.filters() ;
    return {
      from: startOf( at?.from )?.toISOString(),
      to: startOf( at?.to, 1 )?.toISOString(),
      by: by?.choices?.join( ',' ),
      action: action?.choices?.join( ',' ),
      target: target?.text,
      detail: detail?.text,
    } ;
  }
}
