import { computed, inject, Injectable, signal } from '@angular/core' ;
import { ClientDataStoreService } from '@aster/client-core' ;
import { LaunchpadApiService, Section } from '../api/launchpad-api.service' ;

const REFRESH_MS = 30_000 ;

const CLUSTER = 'launchpad' ;
const CLOSED_KEY = 'closedSections' ;

@Injectable()
export class LaunchpadStore {

  private api = inject( LaunchpadApiService ) ;
  private clientData = inject( ClientDataStoreService ) ;

  // Names. Remembered for the user. Sections that aren't known yet are open
  private closed = signal<string[]>( [] ) ;
  private closedLoaded:Promise<void> | null = null ;

  // Null until the first answer
  readonly sections = signal<Section[] | null>( null ) ;
  readonly error = signal<string | null>( null ) ;

  // Without the empty ones, so that a lone column gets the whole width
  readonly columns = computed( () => [ 1, 2 ]
      .map( number => ( {
        number,
        sections: ( this.sections() ?? [] ).filter( s => s.column === number ),
      } ) )
      .filter( column => column.sections.length > 0 ) ) ;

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

  isClosed( section:string ):boolean {
    return this.closed().includes( section ) ;
  }

  async setClosed( section:string, closed:boolean ):Promise<void> {
    if( closed === this.isClosed( section ) ) return ;
    this.closed.update( names => closed ? [ ...names, section ]
                                        : names.filter( name => name !== section ) ) ;
    // For a guest, only until the page is left
    if( !this.clientData.isLoggedIn ) return ;

    try {
      await this.clientData.put( 'personal', CLUSTER, CLOSED_KEY, this.closed() ) ;
    }
    catch( e ) {
      this.error.set( String( e ) ) ;
    }
  }

  private async loadClosed():Promise<void> {
    if( !this.clientData.isLoggedIn ) return ;
    try {
      this.closed.set(
        await this.clientData.getValue<string[]>( 'personal', CLUSTER, CLOSED_KEY, [] ) ) ;
    }
    catch( e ) {
      // The tiles matter more
      console.warn( 'The closed sections could not be read.', e ) ;
    }
  }

  private async load():Promise<void> {
    try {
      // Known before anything shows, so that no section closes before one's eyes
      this.closedLoaded ??= this.loadClosed() ;
      const [ sections ] = await Promise.all( [ this.api.getSections(), this.closedLoaded ] ) ;
      this.sections.set( sections ) ;
      this.error.set( null ) ;
    }
    catch( e ) {
      // The tiles stay: they may still work
      this.error.set( String( e ) ) ;
    }
  }
}
