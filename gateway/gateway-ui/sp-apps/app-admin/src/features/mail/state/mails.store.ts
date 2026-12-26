import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { MailApiService, MailFilter, MailPage } from '../api/mail-api.service' ;

export const NO_FILTER:MailFilter = {
  sender: '',
  state: '',
  text: '',
  from: '',
  to: '',
} ;

@Injectable()
export class MailsStore {

  private api = inject( MailApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly filter = signal( NO_FILTER ) ;
  readonly page = signal<MailPage | null>( null ) ;
  readonly selected = signal<ReadonlySet<number>>( new Set() ) ;

  readonly selectedIds = computed( () => [ ...this.selected() ] ) ;
  readonly areAllSelected = computed( () => {
    const mails = this.page()?.mails ?? [] ;
    return mails.length > 0 && mails.every( m => this.selected().has( m.id ) ) ;
  } ) ;

  // Only the last question counts, whichever answer comes last
  private version = 0 ;

  async load( page:number ):Promise<void> {
    const version = ++this.version ;
    try {
      const result = await this.api.search( this.filter(), page ) ;
      if( version === this.version ) {
        this.page.set( result ) ;
        // What can't be seen can't be deleted by mistake
        const shown = new Set( result.mails.map( m => m.id ) ) ;
        this.selected.update( s => new Set( [ ...s ].filter( id => shown.has( id ) ) ) ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  change( part:Partial<MailFilter> ):Promise<void> {
    this.filter.update( f => ( { ...f, ...part } ) ) ;
    return this.load( 0 ) ;
  }

  toggle( id:number ) {
    const all = new Set( this.selected() ) ;
    if( !all.delete( id ) ) {
      all.add( id ) ;
    }
    this.selected.set( all ) ;
  }

  toggleAll() {
    const mails = this.page()?.mails ?? [] ;
    this.selected.set( new Set( this.areAllSelected() ? [] : mails.map( m => m.id ) ) ) ;
  }

  downloadUrl():string {
    return this.api.downloadUrl( this.selectedIds() ) ;
  }

  resend():Promise<void> {
    return this.act( () => this.api.resend( this.selectedIds() ), 'Queued again' ) ;
  }

  delete():Promise<void> {
    return this.act( () => this.api.delete( this.selectedIds() ), 'Deleted' ) ;
  }

  private async act( action:() => Promise<void>, done:string ):Promise<void> {
    try {
      await action() ;
      this.selected.set( new Set() ) ;
      this.alerts.success( done ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    await this.load( this.page()?.page ?? 0 ) ;
  }
}
