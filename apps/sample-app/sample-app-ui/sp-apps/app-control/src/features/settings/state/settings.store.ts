import { inject, Injectable, signal } from '@angular/core' ;
import { Alert, ClientDataStoreService, ClientDataTree, defineClusters, TableView,
         textColumn } from '@aster/client-core' ;
import { Setting, SettingsApiService } from '../api/settings-api.service' ;

const CLUSTERS = defineClusters( 'control', 'personal', {
  name: 'Control',
  children: {
    settings: { name: 'Settings page' },
  },
} ) ;
const COLUMN_KEY = 'sortColumn' ;
const DESCENDING_KEY = 'sortDescending' ;

/** Keeps each user's own order on the server. */
class SettingsTable extends TableView<Setting> {

  constructor( settings:() => Setting[], private saveSort:() => void ) {
    super( settings, {
      name: textColumn( s => s.configName ),
      description: textColumn( s => s.description ),
      value: textColumn( s => s.value ),
    } ) ;
  }

  override toggleSort( column:string ) {
    super.toggleSort( column ) ;
    this.saveSort() ;
  }
}

@Injectable()
export class SettingsStore {

  private api = inject( SettingsApiService ) ;
  private alerts = inject( Alert.AlertService ) ;
  private clientData = new ClientDataTree( inject( ClientDataStoreService ), CLUSTERS ) ;

  private settings = signal<Setting[]>( [] ) ;
  readonly table = new SettingsTable( () => this.settings(), () => this.saveSort() ) ;

  async load():Promise<void> {
    try {
      const [ settings, choices ] = await Promise.all( [
        this.api.getSettings(),
        this.clientData.load(),
      ] ) ;
      this.settings.set( settings ) ;
      const { [ COLUMN_KEY ]: column, [ DESCENDING_KEY ]: descending } = choices[ CLUSTERS.settings.path ] ?? {} ;
      if( typeof column === 'string' && column in this.table.columns ) {
        this.table.sort.set( {
          column,
          descending: descending === true,
        } ) ;
      }
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  async setValue( setting:Setting, value:string ):Promise<void> {
    try {
      const saved = await this.api.setValue( setting.configName, value ) ;
      this.settings.update(
        list => list.map( s => s.configName === saved.configName ? saved : s ) ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  private async saveSort():Promise<void> {
    const sort = this.table.sort() ;
    try {
      await this.clientData.put( CLUSTERS.settings, COLUMN_KEY, sort?.column ?? '' ) ;
      await this.clientData.put( CLUSTERS.settings, DESCENDING_KEY, sort?.descending ?? false ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  failNextTidy():Promise<void> {
    return this.causeTrouble( () => this.api.failNextTidy(), 'The next run of the tidy job will fail.' ) ;
  }

  crash():Promise<void> {
    return this.causeTrouble( () => this.api.crash(), 'The server has crashed, and should be back in a moment.' ) ;
  }

  becomeUnhealthy():Promise<void> {
    return this.causeTrouble( () => this.api.becomeUnhealthy(), 'The server says it is unhealthy until it is restarted.' ) ;
  }

  private async causeTrouble( call:() => Promise<string>, message:string ):Promise<void> {
    try {
      await call() ;
      this.alerts.info( message ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }
}
