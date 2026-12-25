import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export interface HistoryEntry {
  id:number ;
  at:string ;
  // Null if it happened without a user
  loginName:string | null ;
  action:string ;
  target:string | null ;
  result:'OK' | 'REFUSED' | 'FAILED' ;
  detail:string | null ;
}

export interface HistoryPage {
  entries:HistoryEntry[] ;
  page:number ;
  totalPages:number ;
  totalEntries:number ;
}

/** Empty parts match everything. The dates are days, both included. */
export interface HistoryFilter {
  user:string ;
  action:string ;
  target:string ;
  result:string ;
  from:string ;
  to:string ;
}

@Injectable( {
  providedIn: 'root'
} )
export class HistoryApiService extends RemoteService {

  getActions():Promise<string[]> {
    return this.getPromise( '/Admin/Audit/Action' ) ;
  }

  search( filter:HistoryFilter, page:number ):Promise<HistoryPage> {
    const params = new URLSearchParams( { page: String( page ) } ) ;
    for( const name of [ 'user', 'action', 'target', 'result' ] as const ) {
      if( filter[ name ].trim() ) params.set( name, filter[ name ].trim() ) ;
    }
    if( filter.from ) params.set( 'from', this.beginningOf( filter.from, 0 ) ) ;
    if( filter.to ) params.set( 'to', this.beginningOf( filter.to, 1 ) ) ;
    return this.getPromise( `/Admin/Audit?${params}` ) ;
  }

  // In the time zone of the browser, like the times that are shown
  private beginningOf( day:string, daysLater:number ):string {
    const [ year, month, date ] = day.split( '-' ).map( Number ) ;
    return new Date( year, month - 1, date + daysLater ).toISOString() ;
  }
}
