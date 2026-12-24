import { Injectable } from '@angular/core' ;
import { RemoteService, SessionUser } from '@aster/client-core' ;

export interface UserSession {
  id:number ;
  // Such as "Chrome on Mac"
  device:string ;
  address:string ;
  createdAt:string ;
  lastUsedAt:string ;
  isCurrent:boolean ;
}

@Injectable( {
  providedIn: 'root'
} )
export class AccountApiService extends RemoteService {

  login( loginName:string, password:string ):Promise<SessionUser> {
    return this.postPromise( '/Session/Login', { loginName, password }, true ) ;
  }

  changePassword( currentPassword:string, newPassword:string ):Promise<void> {
    return this.putPromise( '/Account/Password', { currentPassword, newPassword }, true ) ;
  }

  getSessions():Promise<UserSession[]> {
    return this.getPromise( '/Account/Session' ) ;
  }

  endSession( id:number ):Promise<void> {
    return this.deletePromise( `/Account/Session/${id}` ) ;
  }
}
