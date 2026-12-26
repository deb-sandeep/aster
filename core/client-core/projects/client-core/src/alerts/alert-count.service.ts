import { HttpClient } from '@angular/common/http' ;
import { inject, Injectable, signal } from '@angular/core' ;
import { firstValueFrom } from 'rxjs' ;
import { APIResponse } from '../services/api-response' ;
import { SessionService } from '../session/session.service' ;

export interface AlertCount {
  unread:number ;
  // One of them is an error or worse, and still lasts
  urgent:boolean ;
}

const COUNT_API = '/api/gateway/Alert/Count' ;
const REFRESH_MS = 30_000 ;

/** The unread alerts of the user, for the bell in the header. */
@Injectable( {
  providedIn: 'root'
} )
export class AlertCountService {

  private http = inject( HttpClient ) ;
  private session = inject( SessionService ) ;

  private current = signal<AlertCount | null>( null ) ;
  private timer?:ReturnType<typeof setInterval> ;

  /** Null for a guest, or if the gateway doesn't know alerts. */
  readonly count = this.current.asReadonly() ;

  private refreshIfVisible = () => {
    if( !document.hidden ) {
      this.refresh() ;
    }
  }

  /** For the header. */
  start() {
    if( !this.session.isLoggedIn() ) return ;
    this.refresh() ;
    this.timer = setInterval( this.refreshIfVisible, REFRESH_MS ) ;
    document.addEventListener( 'visibilitychange', this.refreshIfVisible ) ;
  }

  stop() {
    clearInterval( this.timer ) ;
    document.removeEventListener( 'visibilitychange', this.refreshIfVisible ) ;
  }

  /** After the user has read something. */
  async refresh():Promise<void> {
    try {
      const res = await firstValueFrom( this.http.get<APIResponse<AlertCount | null>>( COUNT_API ) ) ;
      this.current.set( res.data ) ;
    }
    catch {
      // The page itself works without it. The last count stays
    }
  }
}
