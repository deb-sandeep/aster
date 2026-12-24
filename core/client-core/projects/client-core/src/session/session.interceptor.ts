import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http' ;
import { inject, Injector } from '@angular/core' ;
import { tap } from 'rxjs' ;
import { SessionService } from './session.service' ;

const SESSION_API = '/api/gateway/Session/' ;

/** Reacts to every API call refused with 401, whichever service made it. */
export const sessionInterceptor:HttpInterceptorFn = ( req, next ) => {
  const injector = inject( Injector ) ;
  const isWatched = req.url.startsWith( '/api/' ) && !req.url.startsWith( SESSION_API ) ;

  return next( req ).pipe( tap( {
    error: err => {
      if( isWatched && err instanceof HttpErrorResponse && err.status === 401 ) {
        // Fetched late: SessionService itself needs HttpClient
        injector.get( SessionService ).loginRequired() ;
      }
    }
  } ) ) ;
} ;
