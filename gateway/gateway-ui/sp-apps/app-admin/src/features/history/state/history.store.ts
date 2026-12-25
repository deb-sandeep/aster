import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { HistoryApiService, HistoryFilter, HistoryPage } from '../api/history-api.service' ;

export const NO_FILTER:HistoryFilter = {
  user: '',
  action: '',
  target: '',
  result: '',
  from: '',
  to: '',
} ;

@Injectable()
export class HistoryStore {

  private api = inject( HistoryApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly filter = signal( NO_FILTER ) ;
  readonly page = signal<HistoryPage | null>( null ) ;
  readonly actions = signal<string[]>( [] ) ;

  // Only the last question counts, whichever answer comes last
  private version = 0 ;

  async open():Promise<void> {
    await this.load( 0 ) ;
    try {
      this.actions.set( await this.api.getActions() ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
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
      this.alerts.error( String( e ) ) ;
    }
  }

  change( part:Partial<HistoryFilter> ):Promise<void> {
    this.filter.update( f => ( { ...f, ...part } ) ) ;
    return this.load( 0 ) ;
  }
}
