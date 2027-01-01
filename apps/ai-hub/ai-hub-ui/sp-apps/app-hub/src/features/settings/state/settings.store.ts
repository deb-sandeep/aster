import { computed, Injectable, signal } from '@angular/core' ;
import { Central, HubEvent, Setting } from '../../../shared/entities/hub' ;
import { BaseStore } from '../../../shared/state/base.store' ;

@Injectable()
export class SettingsStore extends BaseStore {

  readonly settings = signal<Setting[]>( [] ) ;
  readonly events = signal<HubEvent[]>( [] ) ;
  private central = signal<Central | null>( null ) ;

  readonly paidModels = computed( () =>
    Object.entries( this.central()?.tiers ?? {} ).filter( ( [ , tier ] ) => tier === 'PAID' ).map( ( [ name ] ) => name ) ) ;

  load():Promise<boolean> {
    return this.attempt( async () => {
      const [ settings, events, central ] = await Promise.all( [
        this.api.getSettings(), this.api.getEvents(), this.api.getCentral(),
      ] ) ;
      this.settings.set( settings ) ;
      this.events.set( events ) ;
      this.central.set( central ) ;
    } ) ;
  }

  async save( setting:Setting, value:string ):Promise<void> {
    await this.attempt( async () => {
      await this.api.saveSetting( setting.configName, value ) ;
      this.alerts.success( `Saved: ${setting.description}` ) ;
    } ) ;
    await this.load() ;
  }
}
