import { inject } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { MedsApiService } from '../api/meds-api.service' ;

export abstract class BaseStore {

  protected api = inject( MedsApiService ) ;
  protected alerts = inject( Alert.AlertService ) ;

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
