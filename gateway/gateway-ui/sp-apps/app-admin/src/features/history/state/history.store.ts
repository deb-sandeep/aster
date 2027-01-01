import { inject, Injectable, signal } from '@angular/core' ;
import { Alert, choiceColumn, ColumnChoice, dateColumn, SearchHead, startOf, textColumn } from '@aster/client-core' ;
import { HistoryApiService, HistoryEntry, HistoryFilter, HistoryPage } from '../api/history-api.service' ;

const RESULTS:ColumnChoice[] = [ 'OK', 'REFUSED', 'FAILED' ].map( id => ( {
  id,
  label: id === 'OK' ? id : textOf( id ),
} ) ) ;

@Injectable()
export class HistoryStore {

  private api = inject( HistoryApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly page = signal<HistoryPage | null>( null ) ;
  private actions = signal<string[]>( [] ) ;

  readonly table = new SearchHead<HistoryEntry>( {
    time: dateColumn( e => e.at ),
    user: textColumn( e => e.loginName ),
    action: choiceColumn( e => e.action ),
    target: textColumn( e => e.target ),
    result: choiceColumn( e => e.result ),
    detail: textColumn( e => e.detail ),
  }, {
    action: () => this.actions().map( id => ( {
      id,
      label: textOf( id ),
    } ) ),
    result: () => RESULTS,
  }, () => this.load( 0 ) ) ;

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
      const result = await this.api.search( this.filter(), this.table.sort(), page ) ;
      if( version === this.version ) {
        this.page.set( result ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  private filter():HistoryFilter {
    const { time, user, action, target, result, detail } = this.table.filters() ;
    return {
      user: user?.text,
      actions: action?.choices,
      target: target?.text,
      results: result?.choices,
      detail: detail?.text,
      from: startOf( time?.from ),
      to: startOf( time?.to, 1 ),
    } ;
  }
}

/** 'NEW_VERSION' becomes 'New version'. */
export function textOf( code:string ):string {
  const text = code.toLowerCase().replaceAll( '_', ' ' ) ;
  return text.charAt( 0 ).toUpperCase() + text.substring( 1 ) ;
}
