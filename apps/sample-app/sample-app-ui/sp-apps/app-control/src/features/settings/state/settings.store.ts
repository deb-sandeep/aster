import { computed, inject, Injectable, signal } from '@angular/core' ;
import { Alert, ClientDataStoreService, ClientDataTree, defineClusters } from '@aster/client-core' ;
import { Setting, SettingsApiService } from '../api/settings-api.service' ;

const CLUSTERS = defineClusters( 'control', 'personal', {
  name: 'Control',
  children: {
    settings: { name: 'Settings page' },
  },
} ) ;
const DESCENDING_KEY = 'sortDescending' ;

@Injectable()
export class SettingsStore {

  private api = inject( SettingsApiService ) ;
  private alerts = inject( Alert.AlertService ) ;
  private clientData = new ClientDataTree( inject( ClientDataStoreService ), CLUSTERS ) ;

  private unsorted = signal<Setting[]>( [] ) ;

  /** Each user's own choice, kept on the server. */
  readonly isDescending = signal( false ) ;
  readonly settings = computed( () => {
    const sign = this.isDescending() ? -1 : 1 ;
    return [ ...this.unsorted() ].sort(
      ( a, b ) => sign * a.configName.localeCompare( b.configName ) ) ;
  } ) ;

  async load():Promise<void> {
    try {
      const [ settings, choices ] = await Promise.all( [
        this.api.getSettings(),
        this.clientData.load(),
      ] ) ;
      this.unsorted.set( settings ) ;
      this.isDescending.set( choices[ CLUSTERS.settings.path ]?.[ DESCENDING_KEY ] === true ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  async setValue( setting:Setting, value:string ):Promise<void> {
    try {
      const saved = await this.api.setValue( setting.configName, value ) ;
      this.unsorted.update(
        list => list.map( s => s.configName === saved.configName ? saved : s ) ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
  }

  async toggleOrder():Promise<void> {
    this.isDescending.update( d => !d ) ;
    try {
      await this.clientData.put( CLUSTERS.settings, DESCENDING_KEY, this.isDescending() ) ;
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
