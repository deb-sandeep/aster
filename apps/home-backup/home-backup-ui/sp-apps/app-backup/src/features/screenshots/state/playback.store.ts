import { inject, Injectable, signal } from '@angular/core' ;
import { Alert, ClientDataStoreService } from '@aster/client-core' ;

const CLUSTER = 'screenshots' ;
const PAUSED_KEY = 'filmPaused' ;

/** Whether films play by themselves. Remembered for the user, on every device. */
@Injectable()
export class PlaybackStore {

  private clientData = inject( ClientDataStoreService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly paused = signal( false ) ;

  /** Until then, no film should start. */
  readonly isKnown = signal( false ) ;

  constructor() {
    this.load() ;
  }

  async setPaused( paused:boolean ):Promise<void> {
    const isSame = this.isKnown() && this.paused() === paused ;
    this.paused.set( paused ) ;
    this.isKnown.set( true ) ;
    if( isSame ) return ;

    try {
      await this.clientData.put( 'personal', CLUSTER, PAUSED_KEY, paused ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  private async load():Promise<void> {
    let paused = false ;
    try {
      paused = await this.clientData.getValue( 'personal', CLUSTER, PAUSED_KEY, false ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    // A click in the meantime counts more
    if( !this.isKnown() ) {
      this.paused.set( paused ) ;
      this.isKnown.set( true ) ;
    }
  }
}
