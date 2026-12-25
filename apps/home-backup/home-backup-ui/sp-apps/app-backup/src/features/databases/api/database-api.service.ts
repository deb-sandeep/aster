import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export interface RestorePoint {
  id:string ;
  database:string ;
  takenAt:string ;
  bytes:number | null ;
}

export interface DatabaseInfo {
  name:string ;
  server:string ;
  // Newest first
  restorePoints:RestorePoint[] ;
}

export interface Databases {
  configured:boolean ;
  databases:DatabaseInfo[] ;
  repositoryBytes:number ;
  retention:string ;
  error:string | null ;
}

@Injectable( {
  providedIn: 'root'
} )
export class DatabaseApiService extends RemoteService {

  getDatabases():Promise<Databases> {
    return this.getPromise( '/Database' ) ;
  }
}
