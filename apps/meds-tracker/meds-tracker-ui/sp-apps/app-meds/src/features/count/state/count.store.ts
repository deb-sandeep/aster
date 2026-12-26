import { computed, Injectable, signal } from '@angular/core' ;
import { today } from '../../../shared/entities/day' ;
import { Medicine } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

/** SET replaces the stock, and ADD adds to it. */
export type CountMode = 'SET' | 'ADD' ;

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
  entered:number | null ;
  // The stock after saving. Null if this medicine doesn't change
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

  readonly mode = signal<CountMode>( 'SET' ) ;
  readonly withUnused = signal( false ) ;

  readonly rows = computed<CountRow[]>(
    () => this.medicines().filter( m => m.inUse || this.withUnused() && m.left > 0 )
              .map( m => this.toRow( m, this.typed()[ m.id ] ?? NOTHING ) ) ) ;

  readonly changed = computed( () => this.rows().filter( r => r.total !== null ) ) ;

  private toRow( medicine:Medicine, typed:Typed ):CountRow {
    // Nobody can look into a spray, so its open one can be left to Aster
    const isAdding = this.mode() === 'ADD' ;
    const isAssumed = !isAdding && medicine.form === 'SPRAY' && typed.full !== '' && typed.open === '' ;
    const open = isAssumed ? medicine.left % medicine.packSize : +typed.open ;
    const entered = typed.full === '' && typed.open === ''
      ? null : +typed.full * medicine.packSize + open ;
    const isChanged = entered !== null && !( isAdding && entered === 0 ) ;
    return {
      medicine,
      ...typed,
      entered,
      total: isChanged ? entered + ( isAdding ? medicine.left : 0 ) : null,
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
      const rows = this.changed() ;
      const isAdding = this.mode() === 'ADD' ;
      const amounts = Object.fromEntries( rows.map( r => [ r.medicine.id, r.entered! ] ) ) ;
      this.medicines.set( isAdding ? await this.api.addStock( today(), amounts )
                                   : await this.api.count( today(), amounts ) ) ;
      this.typed.set( {} ) ;
      this.alerts.success( `${isAdding ? 'Added' : 'Counted'}: ${rows.map( r => r.medicine.name ).join( ', ' )}` ) ;
    } ) ;
  }
}
