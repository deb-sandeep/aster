import { computed, inject, Injectable, signal } from '@angular/core' ;
import { ClientDataStoreService, RemoteError } from '@aster/client-core' ;
import { Central, CentralSetup, GatewayTest, Version } from '../../../shared/entities/hub' ;
import { BaseStore } from '../../../shared/state/base.store' ;

const CLUSTER = 'models' ;
const HIDES_UNUSED_KEY = 'hidesUnused' ;

interface Change {
  setup:CentralSetup ;
  note:string ;
  // What it would break
  problems:string[] ;
}

/** Gateways, models and aliases. Each change is saved at once, as a new version. */
@Injectable()
export class ModelsStore extends BaseStore {

  private clientData = inject( ClientDataStoreService ) ;

  readonly central = signal<Central | null>( null ) ;
  readonly versions = signal<Version[] | null>( null ) ;
  readonly tests = signal<Record<string, GatewayTest>>( {} ) ;
  readonly testing = signal<string | null>( null ) ;
  // Waits for the user to agree that it breaks applications
  readonly doubtful = signal<Change | null>( null ) ;

  // Remembered for the user. Null until that is known
  readonly hidesUnused = signal<boolean | null>( null ) ;

  readonly setup = computed( () => this.central()?.setup ?? {
    gateways: {},
    models: {},
    aliases: {},
  } ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.central.set( await this.api.getCentral() ) ) ;
  }

  loadChoice():Promise<boolean> {
    return this.attempt( async () => {
      const hides = await this.clientData.getValue( 'personal', CLUSTER, HIDES_UNUSED_KEY, false ) ;
      // A click in the meantime counts more
      this.hidesUnused.update( h => h ?? hides ) ;
    } ) ;
  }

  toggleUnused():Promise<boolean> {
    const hides = !this.hidesUnused() ;
    this.hidesUnused.set( hides ) ;
    return this.attempt( async () => {
      await this.clientData.put( 'personal', CLUSTER, HIDES_UNUSED_KEY, hides ) ;
    } ) ;
  }

  /** Rejects if the server refuses it, for the dialog to show. */
  async save( setup:CentralSetup, note:string ):Promise<void> {
    try {
      await this.store( setup, note, false ) ;
    }
    catch( e ) {
      if( e instanceof RemoteError && e.status === 409 && Array.isArray( e.data ) ) {
        this.doubtful.set( {
          setup,
          note,
          problems: e.data as string[],
        } ) ;
        return ;
      }
      throw e ;
    }
  }

  async saveAllTheSame():Promise<void> {
    const change = this.doubtful() ;
    this.doubtful.set( null ) ;
    if( change ) {
      await this.attempt( () => this.store( change.setup, change.note, true ) ) ;
    }
  }

  saveQuietly( setup:CentralSetup, note:string ):Promise<boolean> {
    return this.attempt( () => this.save( setup, note ) ) ;
  }

  async saveKey( gateway:string, key:string ):Promise<void> {
    await this.api.saveGatewayKey( gateway, key ) ;
    await this.load() ;
  }

  async test( gateway:string ):Promise<void> {
    this.testing.set( gateway ) ;
    await this.attempt( async () => {
      const result = await this.api.testGateway( gateway ) ;
      this.tests.update( t => ( { ...t, [ gateway ]: result } ) ) ;
    } ) ;
    this.testing.set( null ) ;
  }

  openVersions():Promise<boolean> {
    return this.attempt( async () => this.versions.set( await this.api.getVersions( null ) ) ) ;
  }

  async restore( id:number ):Promise<void> {
    await this.attempt( async () => {
      const version = await this.api.getVersion( id ) ;
      await this.save( JSON.parse( version.content! ), `Version ${id} again` ) ;
    } ) ;
    this.versions.set( null ) ;
  }

  private async store( setup:CentralSetup, note:string, force:boolean ) {
    await this.api.saveCentral( this.central()!.version, setup, note, force ) ;
    await this.load() ;
    this.alerts.success( `Saved, and in force: ${note}` ) ;
  }
}
