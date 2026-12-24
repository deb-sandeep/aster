import { HttpErrorResponse } from '@angular/common/http' ;
import { APIResponse } from './api-response' ;

const SYSTEM_ERROR = 'System error. Check logs for details.' ;

/** Why a remote call failed. As text, it is a message fit for the user. */
export class RemoteError extends Error {

  override readonly name = 'RemoteError' ;

  /**
   * @param status  HTTP status, or 0 if there was no response
   * @param errorId Finds the matching entry in the server's log
   * @param data    Details some refusals carry
   */
  constructor( message:string,
               readonly status:number,
               readonly errorId:string | null = null,
               readonly data:unknown = null ) {
    super( message ) ;
  }

  override toString():string {
    return this.message ;
  }

  /** From anything that HttpClient, or the code reading its response, throws. */
  static async from( err:unknown ):Promise<RemoteError> {
    if( err instanceof RemoteError ) return err ;
    if( !( err instanceof HttpErrorResponse ) ) return new RemoteError( SYSTEM_ERROR, 0 ) ;

    const body = await readBody( err.error ) ;
    const result = body?.executionResult ;
    const errorId = result?.errorId ?? null ;
    let message = result?.message || defaultMessage( err.status ) ;

    // The user can't do anything about these except report them
    if( err.status >= 500 && errorId ) {
      message += ` (error ID ${errorId})` ;
    }
    return new RemoteError( message, err.status, errorId, body?.data ?? null ) ;
  }
}

// A failed download has its envelope in a blob
async function readBody( body:unknown ):Promise<APIResponse | null> {
  try {
    const value = body instanceof Blob ? JSON.parse( await body.text() ) : body ;
    return value?.executionResult ? value : null ;
  }
  catch {
    return null ;
  }
}

function defaultMessage( status:number ):string {
  switch( status ) {
    case 0:   return 'The server can\'t be reached.' ;
    case 502:
    case 503:
    case 504: return 'The application is down.' ;
    default:  return SYSTEM_ERROR ;
  }
}
