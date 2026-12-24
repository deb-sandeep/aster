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

  failNextTidy():Promise<string> {
    return this.postPromise( '/Control/Tidy/FailNext' ) ;
  }
}
