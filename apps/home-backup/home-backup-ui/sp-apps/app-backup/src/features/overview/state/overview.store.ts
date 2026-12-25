import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { KindOverview, OverviewApiService } from '../api/overview-api.service' ;

@Injectable()
export class OverviewStore {

  private api = inject( OverviewApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly kinds = signal<KindOverview[]>( [] ) ;

  async load():Promise<void> {
    try {
      this.kinds.set( await this.api.getOverview() ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }
}
