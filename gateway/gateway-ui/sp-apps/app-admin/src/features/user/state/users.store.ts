import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { GatewayRole, User, UserApiService } from '../api/user-api.service' ;

@Injectable()
export class UsersStore {

  private api = inject( UserApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly users = signal<User[]>( [] ) ;

  async load():Promise<void> {
    try {
      this.users.set( await this.api.getUsers() ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  /**
   * Rejects if the user can't be created.
   *
   * @return The one-time password
   */
  async create( loginName:string, displayName:string, role:GatewayRole ):Promise<string> {
    const created = await this.api.createUser( loginName, displayName, role ) ;
    await this.load() ;
    return created.oneTimePassword ;
  }
}
