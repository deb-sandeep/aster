import { HttpClient, HttpHeaders } from '@angular/common/http' ;
import { inject } from '@angular/core' ;
import { firstValueFrom, Observable } from 'rxjs' ;
import { ASTER_APP } from '../app/app-config' ;
import { ModalWaitService } from '../components/modal-wait/modal-wait.service' ;
import { APIResponse } from './api-response' ;
import { RemoteError } from './remote-error' ;

/**
 * Base of every service that calls the application's server. Paths are
 * relative to the application: '/Board/Note' calls '/api/<app-id>/Board/Note'.
 * Calls resolve to the response's data, or reject with a RemoteError.
 */
export abstract class RemoteService {

  protected http = inject( HttpClient ) ;
  protected modalWaitSvc = inject( ModalWaitService ) ;
  protected apiRoot = `/api/${inject( ASTER_APP ).appId}` ;

  protected getPromise<T>( path:string, modalWait = false ):Promise<T> {
    return this.call<T>( url => this.http.get<APIResponse<T>>( url ), path, modalWait ) ;
  }

  protected postPromise<T>( path:string, body:any = {}, modalWait = false ):Promise<T> {
    return this.call<T>( url => this.http.post<APIResponse<T>>( url, body ), path, modalWait ) ;
  }

  protected putPromise<T>( path:string, body:any = {}, modalWait = false ):Promise<T> {
    return this.call<T>( url => this.http.put<APIResponse<T>>( url, body ), path, modalWait ) ;
  }

  /**
   * PUTs any JSON value as the body. putPromise can't carry a bare string:
   * HttpClient sends a string body as text/plain, not as a JSON string.
   */
  protected putJsonPromise<T>( path:string, value:unknown, modalWait = false ):Promise<T> {
    const headers = new HttpHeaders( { 'Content-Type': 'application/json' } ) ;
    const body = JSON.stringify( value ?? null ) ;
    return this.call<T>( url => this.http.put<APIResponse<T>>( url, body, { headers } ),
                         path, modalWait ) ;
  }

  protected deletePromise<T>( path:string, modalWait = false, body?:any ):Promise<T> {
    const options = body !== undefined ? { body } : {} ;
    return this.call<T>( url => this.http.delete<APIResponse<T>>( url, options ), path, modalWait ) ;
  }

  private async call<T>( request:( url:string ) => Observable<APIResponse<T>>,
                         path:string,
                         modalWait:boolean ):Promise<T> {
    if( modalWait ) {
      this.modalWaitSvc.begin() ;
    }

    try {
      return ( await firstValueFrom( request( this.apiRoot + path ) ) ).data ;
    }
    catch( err ) {
      throw await RemoteError.from( err ) ;
    }
    finally {
      if( modalWait ) {
        this.modalWaitSvc.end() ;
      }
    }
  }
}
