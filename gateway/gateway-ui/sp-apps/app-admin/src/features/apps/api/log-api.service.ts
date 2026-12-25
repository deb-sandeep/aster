import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export type Level = 'ERROR' | 'WARN' | 'INFO' ;

export interface LogFile {
  name:string ;
  size:number ;
  modifiedAt:string ;
}

export interface LogEntry {
  at:string | null ;
  level:string | null ;
  requestId:string | null ;
  // With the lines of a stack trace
  text:string ;
}

export interface LogPart {
  start:number ;
  end:number ;
  key:string ;
  restarted:boolean ;
  entries:LogEntry[] ;
}

export interface SearchResult {
  found:{
    file:string ;
    entry:LogEntry ;
  }[] ;
  hasMore:boolean ;
}

@Injectable( {
  providedIn: 'root'
} )
export class LogApiService extends RemoteService {

  getFiles( appId:string ):Promise<LogFile[]> {
    return this.getPromise( this.pathOf( appId ) ) ;
  }

  /** @param before Null for the end of the file */
  readBefore( appId:string, file:string, before:number | null, level:Level | null ):Promise<LogPart> {
    return this.getPromise( this.pathOf( appId, file ) + this.query( { before, level } ) ) ;
  }

  /** What was added since a part was read. */
  readAfter( appId:string, file:string, part:LogPart, level:Level | null ):Promise<LogPart> {
    const query = this.query( {
      after: part.end,
      key: part.key,
      level,
    } ) ;
    return this.getPromise( this.pathOf( appId, file ) + query ) ;
  }

  search( appId:string, text:string, level:Level | null ):Promise<SearchResult> {
    return this.getPromise( this.pathOf( appId, 'Search' ) + this.query( { text, level } ), true ) ;
  }

  clean( appId:string ):Promise<void> {
    return this.deletePromise( this.pathOf( appId ), true ) ;
  }

  /** For a link: the browser saves it while it arrives. */
  downloadUrl( appId:string, file:string ):string {
    return this.apiRoot + this.pathOf( appId, file ) + '/Download' ;
  }

  private pathOf( appId:string, file?:string ):string {
    return `/Admin/App/${appId}/Log` + ( file ? '/' + encodeURIComponent( file ) : '' ) ;
  }

  private query( values:Record<string, string | number | null> ):string {
    const params = new URLSearchParams() ;
    for( const [ name, value ] of Object.entries( values ) ) {
      if( value !== null ) params.set( name, String( value ) ) ;
    }
    return '?' + params ;
  }
}
