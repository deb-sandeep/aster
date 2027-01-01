import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert, choiceColumn, dateColumn, numberColumn, numberOf, SearchHead, startOf,
         textColumn } from '@aster/client-core' ;
import { Mail, MailApiService, MailFilter, MailPage } from '../api/mail-api.service' ;
import { MAIL_STATES } from '../components/mail-state.component' ;

const KB = 1024 ;

@Injectable()
export class MailsStore {

  private api = inject( MailApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly page = signal<MailPage | null>( null ) ;
  readonly table = new SearchHead<Mail>( {
    time: dateColumn( m => m.sentAt ?? m.createdAt ),
    sender: choiceColumn( m => m.sender ),
    subject: textColumn( m => m.subject ),
    size: numberColumn( m => m.sizeBytes, 'KB', KB ),
    state: choiceColumn( m => m.state ),
  }, {
    sender: () => ( this.page()?.senders ?? [] ).map( s => ( {
      id: s,
      label: s,
    } ) ),
    state: () => Object.entries( MAIL_STATES ).map( ( [ id, label ] ) => ( {
      id,
      label,
    } ) ),
  }, () => this.load( 0 ) ) ;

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
      const result = await this.api.search( this.filter(), this.table.sort(), page ) ;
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

  private filter():MailFilter {
    const { time, sender, subject, size, state } = this.table.filters() ;
    return {
      senders: sender?.choices,
      states: state?.choices,
      text: subject?.text,
      from: startOf( time?.from ),
      to: startOf( time?.to, 1 ),
      minBytes: wholeOf( size?.from ),
      maxBytes: wholeOf( size?.to ),
    } ;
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

function wholeOf( entered:string | undefined ):number | null {
  const bytes = numberOf( entered, KB ) ;
  return bytes === null ? null : Math.round( bytes ) ;
}
