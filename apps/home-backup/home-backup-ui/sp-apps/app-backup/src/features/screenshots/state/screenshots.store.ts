import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { BackupResult, ResultApiService } from '../../../shared/result-api.service' ;
import { ScreenshotApiService, ScreenshotMonth, ScreenshotSummary } from '../api/screenshot-api.service' ;

/** Shared by the pages of the feature, so that going between them is quick. */
@Injectable()
export class ScreenshotsStore {

  private api = inject( ScreenshotApiService ) ;
  private resultApi = inject( ResultApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  private lastMonth = '' ;

  readonly summary = signal<ScreenshotSummary | null>( null ) ;
  readonly results = signal<BackupResult[]>( [] ) ;
  readonly month = signal<ScreenshotMonth | null>( null ) ;

  private monthNames = computed( () => this.summary()?.months.map( m => m.month ) ?? [] ) ;
  readonly previousMonth = computed( () => this.neighbour( 1 ) ) ;
  readonly nextMonth = computed( () => this.neighbour( -1 ) ) ;

  async loadSummary():Promise<void> {
    try {
      const [ summary, results ] = await Promise.all( [
        this.api.getSummary(),
        this.resultApi.getResults( 'screenshots' ),
      ] ) ;
      this.summary.set( summary ) ;
      this.results.set( results ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  async loadMonth( month:string ):Promise<void> {
    this.lastMonth = month ;
    if( this.month()?.month !== month ) {
      this.month.set( null ) ;
    }
    try {
      const loaded = await this.api.getMonth( month ) ;
      // Another month may have been opened in the meantime
      if( this.lastMonth === month ) {
        this.month.set( loaded ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    if( !this.summary() ) {
      await this.loadSummary() ;
    }
  }

  // The list is newest first
  private neighbour( offset:number ):string | null {
    const names = this.monthNames() ;
    const at = names.indexOf( this.month()?.month ?? '' ) ;
    return at < 0 ? null : names[ at + offset ] ?? null ;
  }
}
