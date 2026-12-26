import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export type AlertSeverity = 'INFO' | 'WARNING' | 'ERROR' | 'CRITICAL' ;

export interface AsterAlert {
  id:number ;
  appId:string ;
  appName:string ;
  severity:AlertSeverity ;
  title:string ;
  detail:string | null ;
  link:string | null ;
  raisedAt:string ;
  lastAt:string ;
  occurrences:number ;
  // Null while the problem lasts
  resolvedAt:string | null ;
  read:boolean ;
  pinned:boolean ;
}

export interface AlertPage {
  // Pinned ones first, then the latest
  alerts:AsterAlert[] ;
  page:number ;
  totalPages:number ;
  totalAlerts:number ;
  apps:{ id:string ; name:string }[] ;
}

export type AlertView = '' | 'open' | 'unread' | 'pinned' ;

/** Empty parts match everything. */
export interface AlertFilter {
  view:AlertView ;
  app:string ;
  severity:string ;
}

@Injectable( {
  providedIn: 'root'
} )
export class AlertApiService extends RemoteService {

  search( filter:AlertFilter, page:number ):Promise<AlertPage> {
    const params = new URLSearchParams( { page: String( page ) } ) ;
    if( filter.view ) params.set( filter.view, 'true' ) ;
    if( filter.app ) params.set( 'app', filter.app ) ;
    if( filter.severity ) params.set( 'severity', filter.severity ) ;
    return this.getPromise( `/Alert?${params}` ) ;
  }

  setRead( id:number, read:boolean ):Promise<void> {
    return this.putPromise( `/Alert/${id}/Read/${read}` ) ;
  }

  setPinned( id:number, pinned:boolean ):Promise<void> {
    return this.putPromise( `/Alert/${id}/Pinned/${pinned}` ) ;
  }

  /** All that the user may see, except those newer than this one. */
  setAllRead( upTo:number ):Promise<void> {
    return this.putPromise( `/Alert/Read?upTo=${upTo}` ) ;
  }
}
