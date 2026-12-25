import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { BackupResult, ResultApiService } from '../../../shared/result-api.service' ;
import { DatabaseApiService, Databases } from '../api/database-api.service' ;

@Injectable()
export class DatabasesStore {

  private api = inject( DatabaseApiService ) ;
  private resultApi = inject( ResultApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly info = signal<Databases | null>( null ) ;
  readonly results = signal<BackupResult[]>( [] ) ;
  readonly restoreTests = signal<BackupResult[]>( [] ) ;

  /** Name of the database whose restore points are shown. */
  readonly opened = signal<string | null>( null ) ;

  async load():Promise<void> {
    try {
      const [ info, results, restoreTests ] = await Promise.all( [
        this.api.getDatabases(),
        this.resultApi.getResults( 'databases' ),
        this.resultApi.getResults( 'restore-test', 12 ),
      ] ) ;
      this.info.set( info ) ;
      this.results.set( results ) ;
      this.restoreTests.set( restoreTests ) ;
      if( info.error ) {
        this.alerts.error( info.error ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  toggle( database:string ) {
    this.opened.update( name => name === database ? null : database ) ;
  }
}
