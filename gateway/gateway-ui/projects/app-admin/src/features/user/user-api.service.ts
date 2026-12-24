import { Injectable } from '@angular/core' ;
import { RemoteService } from '@aster/client-core' ;

export type GatewayRole = 'USER' | 'ADMIN' ;

export interface User {
  id:number ;
  loginName:string ;
  displayName:string ;
  gatewayRole:GatewayRole ;
  enabled:boolean ;
  mustChangePassword:boolean ;
  createdAt:string ;
  lastLoginAt:string | null ;
  // By application ID
  roles:Record<string, string[]> ;
}

export interface UserSession {
  id:number ;
  device:string ;
  address:string ;
  createdAt:string ;
  lastUsedAt:string ;
}

/** The roles that a deployed application declares. */
export interface AppRoles {
  appId:string ;
  name:string ;
  roles:string[] ;
}

export interface NewPassword {
  id:number ;
  // Can't be asked for again
  oneTimePassword:string ;
}

export interface UserDetails {
  displayName:string ;
  gatewayRole:GatewayRole ;
  enabled:boolean ;
}

@Injectable( {
  providedIn: 'root'
} )
export class UserApiService extends RemoteService {

  getAppRoles():Promise<AppRoles[]> {
    return this.getPromise( '/Admin/Role' ) ;
  }

  getUsers():Promise<User[]> {
    return this.getPromise( '/Admin/User' ) ;
  }

  getUser( id:number ):Promise<User> {
    return this.getPromise( `/Admin/User/${id}` ) ;
  }

  createUser( loginName:string, displayName:string, gatewayRole:GatewayRole ):Promise<NewPassword> {
    return this.postPromise( '/Admin/User', { loginName, displayName, gatewayRole }, true ) ;
  }

  updateUser( id:number, details:UserDetails ):Promise<User> {
    return this.putPromise( `/Admin/User/${id}`, details, true ) ;
  }

  deleteUser( id:number ):Promise<void> {
    return this.deletePromise( `/Admin/User/${id}`, true ) ;
  }

  resetPassword( id:number ):Promise<NewPassword> {
    return this.postPromise( `/Admin/User/${id}/ResetPassword`, {}, true ) ;
  }

  /** Replaces the user's roles in one application. */
  setRoles( id:number, appId:string, roles:string[] ):Promise<User> {
    return this.putPromise( `/Admin/User/${id}/Role`, { appId, roles } ) ;
  }

  getSessions( id:number ):Promise<UserSession[]> {
    return this.getPromise( `/Admin/User/${id}/Session` ) ;
  }

  endSessions( id:number ):Promise<void> {
    return this.deletePromise( `/Admin/User/${id}/Session`, true ) ;
  }
}
