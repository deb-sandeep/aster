import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;
import { BackupRun } from '../../../shared/result-api.service' ;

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

  /** Of days that still have a restore point, and recent failures. Newest first. */
  getRuns():Promise<BackupRun[]> {
    return this.getPromise( '/Database/Run' ) ;
  }
}
