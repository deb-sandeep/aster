import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { App, AppAction, AppApiService } from '../api/app-api.service' ;

const REFRESH_MS = 5000 ;

@Injectable()
export class AppsStore {

  private api = inject( AppApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly apps = signal<App[]>( [] ) ;
  // The rows stay while the gateway can't be reached, such as when it restarts
  readonly error = signal<string | null>( null ) ;

  private timer?:ReturnType<typeof setInterval> ;

  private refreshIfVisible = () => {
    if( !document.hidden ) {
      this.load() ;
    }
  }

  open() {
    this.load() ;
    this.timer = setInterval( this.refreshIfVisible, REFRESH_MS ) ;
    document.addEventListener( 'visibilitychange', this.refreshIfVisible ) ;
  }

  close() {
    clearInterval( this.timer ) ;
    document.removeEventListener( 'visibilitychange', this.refreshIfVisible ) ;
  }

  async load():Promise<void> {
    try {
      this.apps.set( await this.api.getApps() ) ;
      this.error.set( null ) ;
    }
    catch( e ) {
      this.error.set( `${e} Trying again every few seconds.` ) ;
    }
  }

  async perform( app:App, action:AppAction ):Promise<void> {
    try {
      const changed = await this.api.perform( app.id, action ) ;
      this.apps.update( apps => apps.map( a => a.id === changed.id ? changed : a ) ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }
}
