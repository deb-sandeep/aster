import { Injectable, signal } from '@angular/core' ;
import { Schedule } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

@Injectable()
export class SettingsStore extends BaseStore {

  readonly schedule = signal<Schedule | null>( null ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.schedule.set( await this.api.getSettings() ) ) ;
  }

  change( values:Partial<Schedule> ) {
    this.schedule.update( s => s && ( { ...s, ...values } ) ) ;
  }

  save():Promise<boolean> {
    return this.attempt( async () => {
      this.schedule.set( await this.api.changeSettings( this.schedule()! ) ) ;
      this.alerts.success( 'Saved' ) ;
    } ) ;
  }
}
