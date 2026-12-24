import { HttpClient, HttpResponse } from '@angular/common/http' ;
import { inject, Injectable } from '@angular/core' ;
import { firstValueFrom } from 'rxjs' ;
import { ASTER_APP } from '../app/app-config' ;
import { RemoteError } from './remote-error' ;

export interface DownloadOptions {
  headers?:Record<string, string> ;
  params?:Record<string, string | number | boolean> ;
  filenameFallback?:string ;
}

/** Saves a response as a file. Paths are relative to the application. */
@Injectable( {
  providedIn: 'root'
} )
export class DownloadService {

  private http = inject( HttpClient ) ;
  private apiRoot = `/api/${inject( ASTER_APP ).appId}` ;

  /** Rejects with a RemoteError. */
  async postForDownload( path:string, body:unknown, opts:DownloadOptions = {} ):Promise<void> {
    let res:HttpResponse<Blob> ;
    try {
      res = await firstValueFrom( this.http.post( this.apiRoot + path, body, {
        responseType: 'blob',
        observe: 'response',
        headers: opts.headers,
        params: opts.params,
      } ) ) ;
    }
    catch( err ) {
      throw await RemoteError.from( err ) ;
    }

    const name = parseFilename( res.headers.get( 'Content-Disposition' ) ?? '' ) ;
    const blobUrl = URL.createObjectURL( res.body ?? new Blob() ) ;
    const a = document.createElement( 'a' ) ;
    a.href = blobUrl ;
    a.download = name || opts.filenameFallback || 'download' ;
    a.click() ;
    URL.revokeObjectURL( blobUrl ) ;
  }
}

export function parseFilename( contentDisposition:string ):string | null {
  const encoded = /filename\*=(?:UTF-8'')?([^;]+)/i.exec( contentDisposition ) ;
  if( encoded ) return decodeURIComponent( encoded[ 1 ].trim().replace( /(^"|"$)/g, '' ) ) ;

  const plain = /filename="?([^";]+)"?/i.exec( contentDisposition ) ;
  return plain ? plain[ 1 ].trim() : null ;
}
