import { computed, Injectable, signal } from '@angular/core' ;
import { choiceColumn, numberColumn, TableView, textColumn } from '@aster/client-core' ;
import { amountText, packName, packText } from '../../../shared/entities/form' ;
import { Medicine } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { dayColumn } from '../../../shared/state/day-column' ;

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

  readonly inUseTable = new TableView<Medicine>( () => this.inUse(), {
    name: textColumn( m => m.name ),
    pack: choiceColumn( m => packText( 1, m ) ),
    price: numberColumn( m => m.packPrice, '₹' ),
    left: numberColumn( m => m.counted ? m.left / m.packSize : null, 'packs' ),
    runsOut: dayColumn( m => m.counted ? m.runsOut : null ),
    lastCounted: dayColumn( m => m.lastCounted ),
  } ) ;

  readonly notInUseTable = new TableView<Medicine>( () => this.notInUse(), {
    name: textColumn( m => m.name ),
    full: numberColumn( fullPacks, 'packs' ),
    open: numberColumn( m => m.left % m.packSize ),
    lastReceived: dayColumn( m => m.lastReceived ),
  } ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.medicines.set( await this.api.getMedicines() ) ) ;
  }

  async delete( medicine:Medicine ):Promise<void> {
    await this.attempt( async () => { await this.api.deleteMedicine( medicine.id ) ; } ) ;
    await this.load() ;
  }
}
