import { HttpClient } from '@angular/common/http' ;
import { computed, inject, Injectable, signal } from '@angular/core' ;
import { firstValueFrom, timeout } from 'rxjs' ;
import { ASTER_APP } from '../app/app-config' ;
import { APIResponse } from '../services/api-response' ;
import { RemoteError } from '../services/remote-error' ;
import { BrowserPage } from './browser-page' ;

export interface SessionUser {
  id:number ;
  loginName:string ;
  displayName:string ;
  // In this application
  roles:string[] ;
  // Until then, the server treats the user as a guest
  mustChangePassword:boolean ;
}

const SESSION_API = '/api/gateway/Session' ;
const LOGIN_PAGE = '/login' ;
const LAUNCHPAD = '/' ;
const LOAD_TIMEOUT_MS = 5000 ;

/** Who is using the application, and what happens when their session ends. */
@Injectable( {
  providedIn: 'root'
} )
export class SessionService {

  private http = inject( HttpClient ) ;
  private page = inject( BrowserPage ) ;
  private appId = inject( ASTER_APP ).appId ;

  private currentUser = signal<SessionUser | null>( null ) ;
  private expired = signal( false ) ;
  private unsavedChecks = new Set<() => boolean>() ;
  private isLeaving = false ;

  /** Null when nobody is logged in. */
  readonly user = this.currentUser.asReadonly() ;
  readonly isLoggedIn = computed( () => this.user() !== null ) ;

  /** The session ended while there was unsaved work. */
  readonly isExpired = this.expired.asReadonly() ;

  hasRole( role:string ):boolean {
    return this.user()?.roles.includes( role ) ?? false ;
  }

  /**
   * Called once, before the application starts. If the gateway doesn't
   * answer, the application starts without a user: it may be open to all.
   */
  async load():Promise<void> {
    try {
      const res = await firstValueFrom(
        this.http.get<APIResponse<SessionUser | null>>( `${SESSION_API}/Me`, {
          params: { app: this.appId },
        } ).pipe( timeout( LOAD_TIMEOUT_MS ) ) ) ;
      this.currentUser.set( res.data ) ;
    }
    catch( err ) {
      console.warn( 'The current user could not be read.', err ) ;
    }
  }

  /** Goes to the login page, which returns to the current address. */
  login() {
    // Several calls can fail at once, but the page is left only once
    if( this.isLeaving ) return ;
    const address = this.page.address() ;
    // Already there
    if( address.split( /[?#]/ )[ 0 ] === LOGIN_PAGE ) return ;
    this.isLeaving = true ;
    this.page.goTo( `${LOGIN_PAGE}?returnTo=${encodeURIComponent( address )}` ) ;
  }

  /** Rejects with a RemoteError if the user is still logged in. */
  async logout():Promise<void> {
    try {
      await firstValueFrom( this.http.post( `${SESSION_API}/Logout`, {} ) ) ;
    }
    catch( err ) {
      const error = await RemoteError.from( err ) ;
      // The session had already ended
      if( error.status !== 401 ) throw error ;
    }
    this.page.goTo( LAUNCHPAD ) ;
  }

  /**
   * Registers a check for unsaved work. While any check returns true, an
   * expired session shows a message instead of leaving the page at once.
   *
   * @return Removes the check. Call it when the page is destroyed.
   */
  addUnsavedCheck( hasUnsavedWork:() => boolean ):() => void {
    this.unsavedChecks.add( hasUnsavedWork ) ;
    return () => this.unsavedChecks.delete( hasUnsavedWork ) ;
  }

  /** For the interceptor, when the server asks for a login. */
  loginRequired() {
    if( [ ...this.unsavedChecks ].some( check => check() ) ) {
      this.expired.set( true ) ;
    }
    else {
      this.login() ;
    }
  }

  /** Stays on the page, so that the user can copy unsaved work. */
  dismissExpired() {
    this.expired.set( false ) ;
  }
}
