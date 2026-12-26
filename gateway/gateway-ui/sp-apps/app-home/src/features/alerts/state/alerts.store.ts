import { inject, Injectable, signal } from '@angular/core' ;
import { Alert, AlertCountService } from '@aster/client-core' ;
import { AlertApiService, AlertFilter, AlertPage, AsterAlert } from '../api/alert-api.service' ;

const REFRESH_MS = 30_000 ;

export const NO_FILTER:AlertFilter = {
  view: '',
  app: '',
  severity: '',
} ;

@Injectable()
export class AlertsStore {

  private api = inject( AlertApiService ) ;
  private counter = inject( AlertCountService ) ;
  private messages = inject( Alert.AlertService ) ;

  readonly filter = signal( NO_FILTER ) ;
  // Null until the first answer
  readonly page = signal<AlertPage | null>( null ) ;
  readonly expandedId = signal<number | null>( null ) ;

  // Only the last question counts, whichever answer comes last
  private version = 0 ;
  private timer?:ReturnType<typeof setInterval> ;

  // Not while one is being read, which could move or vanish
  private refreshIfVisible = () => {
    if( !document.hidden && this.expandedId() === null ) {
      this.load( this.page()?.page ?? 0 ) ;
    }
  }

  open() {
    this.load( 0 ) ;
    this.timer = setInterval( this.refreshIfVisible, REFRESH_MS ) ;
  }

  close() {
    clearInterval( this.timer ) ;
  }

  async load( page:number ):Promise<void> {
    const version = ++this.version ;
    try {
      const result = await this.api.search( this.filter(), page ) ;
      if( version === this.version ) {
        this.page.set( result ) ;
      }
    }
    catch( e ) {
      if( version === this.version ) {
        this.messages.error( String( e ) ) ;
      }
    }
  }

  change( part:Partial<AlertFilter> ):Promise<void> {
    this.filter.update( f => ( { ...f, ...part } ) ) ;
    this.expandedId.set( null ) ;
    return this.load( 0 ) ;
  }

  /** Opening one also marks it as read. */
  async toggle( alert:AsterAlert ):Promise<void> {
    const opens = this.expandedId() !== alert.id ;
    this.expandedId.set( opens ? alert.id : null ) ;
    if( opens && !alert.read ) {
      await this.setRead( alert, true ) ;
    }
  }

  async setRead( alert:AsterAlert, read:boolean ):Promise<void> {
    if( await this.isDone( this.api.setRead( alert.id, read ) ) ) {
      this.replace( { ...alert, read } ) ;
      this.counter.refresh() ;
    }
  }

  /** It moves to the top, or back to its place. */
  async setPinned( alert:AsterAlert, pinned:boolean ):Promise<void> {
    if( await this.isDone( this.api.setPinned( alert.id, pinned ) ) ) {
      await this.load( this.page()?.page ?? 0 ) ;
    }
  }

  async setAllRead():Promise<void> {
    const shown = this.page()?.alerts ?? [] ;
    if( shown.length === 0 ) return ;
    if( await this.isDone( this.api.setAllRead( Math.max( ...shown.map( a => a.id ) ) ) ) ) {
      this.counter.refresh() ;
      await this.load( 0 ) ;
    }
  }

  private replace( alert:AsterAlert ) {
    this.page.update( page => page && ( {
      ...page,
      alerts: page.alerts.map( a => a.id === alert.id ? alert : a ),
    } ) ) ;
  }

  private async isDone( call:Promise<void> ):Promise<boolean> {
    try {
      await call ;
      return true ;
    }
    catch( e ) {
      this.messages.error( String( e ) ) ;
      return false ;
    }
  }
}
