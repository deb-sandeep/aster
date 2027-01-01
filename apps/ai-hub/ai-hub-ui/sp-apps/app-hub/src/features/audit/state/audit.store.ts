import { computed, Injectable, signal } from '@angular/core' ;
import { Job, JobFilter } from '../../../shared/entities/hub' ;
import { BaseStore } from '../../../shared/state/base.store' ;

// As many as the server sends at once
const PAGE = 100 ;

@Injectable()
export class AuditStore extends BaseStore {

  readonly filter = signal<JobFilter>( {} ) ;
  readonly jobs = signal<Job[]>( [] ) ;
  readonly hasMore = signal( false ) ;
  readonly isLoading = signal( false ) ;

  // Those seen so far, since only an operator may read the list
  private seen = signal<Record<number, string>>( {} ) ;
  readonly apps = computed( () => Object.entries( this.seen() ).map( ( [ id, name ] ) => ( {
    id: Number( id ),
    name,
  } ) ) ) ;

  set( values:Partial<JobFilter> ) {
    this.filter.update( f => ( { ...f, ...values } ) ) ;
    this.load() ;
  }

  async load( isMore = false ):Promise<void> {
    const filter = this.filter() ;
    this.isLoading.set( true ) ;
    await this.attempt( async () => {
      const found = await this.api.findJobs( {
        ...filter,
        before: isMore ? this.jobs().at( -1 )?.id : undefined,
      } ) ;
      // The filter was changed in the meantime
      if( filter !== this.filter() ) return ;
      this.jobs.update( jobs => isMore ? [ ...jobs, ...found ] : found ) ;
      this.hasMore.set( found.length === PAGE ) ;
      this.seen.update( s => ( { ...s, ...Object.fromEntries( found.map( j => [ j.appId, j.appName ] ) ) } ) ) ;
    } ) ;
    this.isLoading.set( false ) ;
  }
}
