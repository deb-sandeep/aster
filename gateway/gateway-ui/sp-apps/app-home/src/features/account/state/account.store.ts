import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { AccountApiService, UserSession } from '../api/account-api.service' ;

@Injectable()
export class AccountStore {

  private api = inject( AccountApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly sessions = signal<UserSession[]>( [] ) ;

  async load():Promise<void> {
    try {
      this.sessions.set( await this.api.getSessions() ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  async end( session:UserSession ):Promise<void> {
    try {
      await this.api.endSession( session.id ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    await this.load() ;
  }

  passwordChanged():Promise<void> {
    this.alerts.success( 'Your password was changed' ) ;
    return this.load() ;
  }
}
