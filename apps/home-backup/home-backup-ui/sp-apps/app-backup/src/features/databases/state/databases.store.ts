import { inject, Injectable, signal } from '@angular/core' ;
import { Alert } from '@aster/client-core' ;
import { BackupRun, ResultApiService } from '../../../shared/result-api.service' ;
import { DatabaseApiService, Databases } from '../api/database-api.service' ;

const RUNS = 14 ;
const RESTORE_TESTS = 6 ;

@Injectable()
export class DatabasesStore {

  private api = inject( DatabaseApiService ) ;
  private resultApi = inject( ResultApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  readonly info = signal<Databases | null>( null ) ;
  readonly runs = signal<BackupRun[]>( [] ) ;
  readonly restoreTests = signal<BackupRun[]>( [] ) ;

  /** Name of the database whose restore points are shown. */
  readonly opened = signal<string | null>( null ) ;

  /** Start times of the runs, and restore tests, whose databases are shown. */
  readonly openedRuns = signal<ReadonlySet<string>>( new Set() ) ;

  async load():Promise<void> {
    try {
      const [ info, runs, restoreTests ] = await Promise.all( [
        this.api.getDatabases(),
        this.resultApi.getRuns( 'databases', RUNS ),
        this.resultApi.getRuns( 'restore-test', RESTORE_TESTS ),
      ] ) ;
      this.info.set( info ) ;
      this.runs.set( runs ) ;
      this.restoreTests.set( restoreTests ) ;
      if( info.error ) {
        this.alerts.error( info.error ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  toggleRun( startedAt:string ) {
    this.openedRuns.update( opened => {
      const next = new Set( opened ) ;
      if( !next.delete( startedAt ) ) {
        next.add( startedAt ) ;
      }
      return next ;
    } ) ;
  }

  toggle( database:string ) {
    this.opened.update( name => name === database ? null : database ) ;
  }
}
