import { inject } from '@angular/core' ;
import { Alert, SessionService } from '@aster/client-core' ;
import { HubApiService } from '../api/hub-api.service' ;

export abstract class BaseStore {

  protected api = inject( HubApiService ) ;
  protected alerts = inject( Alert.AlertService ) ;
  private session = inject( SessionService ) ;

  readonly isOperator = this.session.hasRole( 'operator' ) ;
  readonly isAuditor = this.session.hasRole( 'auditor' ) ;

  /** @return False if it failed. The page then shows why */
  protected async attempt( action:() => Promise<void> ):Promise<boolean> {
    try {
      await action() ;
      return true ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
      return false ;
    }
  }
}
