import { inject, Injectable, signal } from '@angular/core' ;
import { LaunchpadApiService, Section } from '../api/launchpad-api.service' ;

const REFRESH_MS = 30_000 ;

@Injectable()
export class LaunchpadStore {

  private api = inject( LaunchpadApiService ) ;

  // Null until the first answer
  readonly sections = signal<Section[] | null>( null ) ;
  readonly error = signal<string | null>( null ) ;

  private timer?:ReturnType<typeof setInterval> ;

  // Coming back to the page shows the state of now, not of when it was left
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

  private async load():Promise<void> {
    try {
      this.sections.set( await this.api.getSections() ) ;
      this.error.set( null ) ;
    }
    catch( e ) {
      // The tiles stay: they may still work
      this.error.set( String( e ) ) ;
    }
  }
}
