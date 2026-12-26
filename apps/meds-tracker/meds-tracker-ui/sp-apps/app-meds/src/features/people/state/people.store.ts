import { Injectable, signal } from '@angular/core' ;
import { Person } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

@Injectable()
export class PeopleStore extends BaseStore {

  readonly people = signal<Person[] | null>( null ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.people.set( await this.api.getPeople() ) ) ;
  }

  /** @return The person, or null if the name was refused */
  async add( name:string ):Promise<Person | null> {
    try {
      return await this.api.addPerson( name ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
      return null ;
    }
  }
}
