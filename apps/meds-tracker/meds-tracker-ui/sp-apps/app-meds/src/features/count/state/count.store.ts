import { computed, Injectable, signal } from '@angular/core' ;
import { today } from '../../../shared/entities/day' ;
import { Medicine } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

/** As entered. Empty means that it wasn't counted. */
interface Typed {
  full:string ;
  open:string ;
}

export interface CountRow {
  medicine:Medicine ;
  full:string ;
  open:string ;
  // Null if nothing is entered
  total:number | null ;
  // The part of an open spray that Aster has calculated, if it is used
  assumedOpen:number | null ;
}

const NOTHING:Typed = {
  full: '',
  open: '',
} ;

@Injectable()
export class CountStore extends BaseStore {

  private medicines = signal<Medicine[]>( [] ) ;
  private typed = signal<Record<number, Typed>>( {} ) ;

  readonly withUnused = signal( false ) ;

  readonly rows = computed<CountRow[]>(
    () => this.medicines().filter( m => m.inUse || this.withUnused() && m.left > 0 )
              .map( m => this.toRow( m, this.typed()[ m.id ] ?? NOTHING ) ) ) ;

  readonly counted = computed( () => this.rows().filter( r => r.total !== null ) ) ;

  private toRow( medicine:Medicine, typed:Typed ):CountRow {
    // Nobody can look into a spray, so its open one can be left to Aster
    const isAssumed = medicine.form === 'SPRAY' && typed.full !== '' && typed.open === '' ;
    const open = isAssumed ? medicine.left % medicine.packSize : +typed.open ;
    return {
      medicine,
      ...typed,
      total: typed.full === '' && typed.open === '' ? null : +typed.full * medicine.packSize + open,
      assumedOpen: isAssumed ? open : null,
    } ;
  }

  load():Promise<boolean> {
    return this.attempt( async () => this.medicines.set( await this.api.getMedicines() ) ) ;
  }

  set( medicine:Medicine, values:Partial<Typed> ) {
    this.typed.update( t => ( {
      ...t,
      [ medicine.id ]: { ...( t[ medicine.id ] ?? NOTHING ), ...values },
    } ) ) ;
  }

  save():Promise<boolean> {
    return this.attempt( async () => {
      const rows = this.counted() ;
      const amounts = Object.fromEntries( rows.map( r => [ r.medicine.id, r.total! ] ) ) ;
      this.medicines.set( await this.api.count( today(), amounts ) ) ;
      this.typed.set( {} ) ;
      this.alerts.success( `Counted: ${rows.map( r => r.medicine.fullName ).join( ', ' )}` ) ;
    } ) ;
  }
}
