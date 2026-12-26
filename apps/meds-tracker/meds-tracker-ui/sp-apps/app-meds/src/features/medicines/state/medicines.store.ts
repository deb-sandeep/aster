import { computed, Injectable, signal } from '@angular/core' ;
import { Medicine } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

@Injectable()
export class MedicinesStore extends BaseStore {

  private medicines = signal<Medicine[]>( [] ) ;

  readonly search = signal( '' ) ;

  private found = computed( () => {
    const text = this.search().trim().toLowerCase() ;
    return this.medicines().filter( m => m.fullName.toLowerCase().includes( text ) ) ;
  } ) ;

  readonly inUse = computed( () => this.found().filter( m => m.inUse ) ) ;
  readonly notInUse = computed( () => this.found().filter( m => !m.inUse ) ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.medicines.set( await this.api.getMedicines() ) ) ;
  }

  async delete( medicine:Medicine ):Promise<void> {
    await this.attempt( async () => { await this.api.deleteMedicine( medicine.id ) ; } ) ;
    await this.load() ;
  }
}
