import { Injectable, signal } from '@angular/core' ;
import { Application, Bounds } from '../../../shared/entities/hub' ;
import { BaseStore } from '../../../shared/state/base.store' ;

@Injectable()
export class ApplicationsStore extends BaseStore {

  readonly apps = signal<Application[]>( [] ) ;
  readonly isLoaded = signal( false ) ;

  async load():Promise<void> {
    await this.attempt( async () => this.apps.set( await this.api.getApps() ) ) ;
    this.isLoaded.set( true ) ;
  }

  add( name:string, bounds:Bounds ):Promise<number> {
    return this.api.addApp( name, bounds ) ;
  }
}
