import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export interface Setting {
  groupName:string ;
  configName:string ;
  value:string ;
  description:string ;
}

const GROUP = 'Notes' ;

@Injectable( {
  providedIn: 'root'
} )
export class SettingsApiService extends RemoteService {

  getSettings():Promise<Setting[]> {
    return this.getPromise( `/NVPConfig/${GROUP}` ) ;
  }

  setValue( configName:string, value:string ):Promise<Setting> {
    return this.putPromise( `/NVPConfig/${GROUP}/${configName}`, { value } ) ;
  }

  /** The process ends right after the answer. */
  crash():Promise<string> {
    return this.postPromise( '/Control/Crash' ) ;
  }

  becomeUnhealthy():Promise<string> {
    return this.postPromise( '/Control/BecomeUnhealthy' ) ;
  }

  failNextTidy():Promise<string> {
    return this.postPromise( '/Control/Tidy/FailNext' ) ;
  }
}
