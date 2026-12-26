import { computed, Injectable, signal } from '@angular/core' ;
import { dayText } from '../../../shared/entities/day' ;
import { amountText, packName, packText, stockText } from '../../../shared/entities/form' ;
import { Medicine } from '../../../shared/entities/meds' ;
import { moneyFilterText } from '../../../shared/entities/money' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { TableView } from '../../../shared/state/table-view' ;

export function fullPacks( m:Medicine ):number {
  return Math.floor( m.left / m.packSize ) ;
}

export function fullText( m:Medicine ):string {
  return `${fullPacks( m )} ${packName( m.packType, fullPacks( m ) )}` ;
}

export function openText( m:Medicine ):string {
  return amountText( m.left % m.packSize, m.form ) ;
}

@Injectable()
export class MedicinesStore extends BaseStore {

  private medicines = signal<Medicine[]>( [] ) ;

  readonly search = signal( '' ) ;

  private found = computed( () => {
    const text = this.search().trim().toLowerCase() ;
    return this.medicines().filter( m => m.name.toLowerCase().includes( text ) ) ;
  } ) ;

  readonly inUse = computed( () => this.found().filter( m => m.inUse ) ) ;
  readonly notInUse = computed( () => this.found().filter( m => !m.inUse ) ) ;

  readonly inUseTable = new TableView<Medicine>( () => this.inUse(), m => m.id, {
    name: { value: m => m.name },
    pack: { value: m => packText( 1, m ) },
    price: {
      value: m => m.packPrice,
      text: m => moneyFilterText( m.packPrice ),
    },
    left: {
      value: m => m.counted ? m.left / m.packSize : null,
      text: m => m.counted ? stockText( m.left, m ) : 'Not counted',
    },
    runsOut: {
      value: m => m.counted ? m.runsOut : null,
      text: m => m.counted ? dayText( m.runsOut ) : '',
    },
    lastCounted: {
      value: m => m.lastCounted,
      text: m => dayText( m.lastCounted ),
    },
  } ) ;

  readonly notInUseTable = new TableView<Medicine>( () => this.notInUse(), m => m.id, {
    name: { value: m => m.name },
    full: {
      value: m => fullPacks( m ),
      text: m => fullText( m ),
    },
    open: {
      value: m => m.left % m.packSize,
      text: m => openText( m ),
    },
    lastReceived: {
      value: m => m.lastReceived,
      text: m => dayText( m.lastReceived ),
    },
  } ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.medicines.set( await this.api.getMedicines() ) ) ;
  }

  async delete( medicine:Medicine ):Promise<void> {
    await this.attempt( async () => { await this.api.deleteMedicine( medicine.id ) ; } ) ;
    await this.load() ;
  }
}
