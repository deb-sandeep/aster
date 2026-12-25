import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { BackupResult, ResultApiService } from '../../../shared/result-api.service' ;
import { ScreenshotApiService, ScreenshotSummary } from '../api/screenshot-api.service' ;

/** The backup of the screenshots: how many there are, and the runs that fetched them. */
@Injectable()
export class ScreenshotsStore {

  private api = inject( ScreenshotApiService ) ;
  private resultApi = inject( ResultApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly summary = signal<ScreenshotSummary | null>( null ) ;
  readonly results = signal<BackupResult[]>( [] ) ;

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
}
