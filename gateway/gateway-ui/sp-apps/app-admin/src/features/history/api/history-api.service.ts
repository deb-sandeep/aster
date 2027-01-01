import { Injectable } from '@angular/core' ;
import { ColumnSort, RemoteService } from '@aster/client-core' ;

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

/** Parts that are left out match everything. */
export interface HistoryFilter {
  user?:string ;
  actions?:string[] ;
  target?:string ;
  results?:string[] ;
  detail?:string ;
  // From the first on, and before the second
  from?:Date | null ;
  to?:Date | null ;
}

@Injectable( {
  providedIn: 'root'
} )
export class HistoryApiService extends RemoteService {

  getActions():Promise<string[]> {
    return this.getPromise( '/Admin/Audit/Action' ) ;
  }

  search( filter:HistoryFilter, sort:ColumnSort | null, page:number ):Promise<HistoryPage> {
    const params = new URLSearchParams( { page: String( page ) } ) ;
    for( const name of [ 'user', 'target', 'detail' ] as const ) {
      if( filter[ name ]?.trim() ) params.set( name, filter[ name ].trim() ) ;
    }
    filter.actions?.forEach( a => params.append( 'action', a ) ) ;
    filter.results?.forEach( r => params.append( 'result', r ) ) ;
    if( filter.from ) params.set( 'from', filter.from.toISOString() ) ;
    if( filter.to ) params.set( 'to', filter.to.toISOString() ) ;
    if( sort ) {
      params.set( 'sort', sort.column.toUpperCase() ) ;
      params.set( 'descending', String( sort.descending ) ) ;
    }
    return this.getPromise( `/Admin/Audit?${params}` ) ;
  }
}
