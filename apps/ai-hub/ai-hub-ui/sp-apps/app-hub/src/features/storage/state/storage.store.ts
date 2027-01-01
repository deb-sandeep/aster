import { computed, Injectable, OnDestroy, signal } from '@angular/core' ;
import { PruneRequest, Size, StorageOverview } from '../../../shared/entities/hub' ;
import { daysAgo } from '../../../shared/entities/words' ;
import { BaseStore } from '../../../shared/state/base.store' ;

const POLL_MS = 1500 ;
// The hub has no older jobs
const FIRST_DAY = '2027-01-01' ;
const KEEP_DAYS = 90 ;

@Injectable()
export class StorageStore extends BaseStore implements OnDestroy {

  readonly overview = signal<StorageOverview | null>( null ) ;
  readonly request = signal<PruneRequest>( {
    from: FIRST_DAY,
    to: daysAgo( KEEP_DAYS ) > FIRST_DAY ? daysAgo( KEEP_DAYS ) : FIRST_DAY,
    app: null,
    rows: false,
  } ) ;
  readonly preview = signal<Size | null>( null ) ;

  readonly isPruning = computed( () => this.overview()?.pruning?.active ?? false ) ;

  private timer:ReturnType<typeof setTimeout> | undefined ;
  private isOver = false ;

  async load():Promise<void> {
    await this.attempt( async () => this.overview.set( await this.api.getStorage() ) ) ;
    clearTimeout( this.timer ) ;
    if( this.isPruning() && !this.isOver ) {
      this.timer = setTimeout( () => this.load(), POLL_MS ) ;
    }
  }

  ngOnDestroy() {
    this.isOver = true ;
    clearTimeout( this.timer ) ;
  }

  change( values:Partial<PruneRequest> ) {
    this.request.update( r => ( { ...r, ...values } ) ) ;
    // It was for another request
    this.preview.set( null ) ;
  }

  look():Promise<boolean> {
    return this.attempt( async () => this.preview.set( await this.api.previewPruning( this.request() ) ) ) ;
  }

  async prune():Promise<void> {
    await this.attempt( async () => { await this.api.prune( this.request() ) ; } ) ;
    this.preview.set( null ) ;
    await this.load() ;
  }

  async cancel():Promise<void> {
    await this.attempt( async () => { await this.api.cancelPruning() ; } ) ;
    await this.load() ;
  }
}
