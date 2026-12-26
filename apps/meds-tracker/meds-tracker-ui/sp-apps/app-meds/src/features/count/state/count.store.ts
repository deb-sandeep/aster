import { computed, Injectable, signal } from '@angular/core' ;
import { today } from '../../../shared/entities/day' ;
import { Day, Medicine, Order, OrderItem } from '../../../shared/entities/meds' ;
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

/** What came with an order, for one of its medicines. */
export interface ReceivedRow {
  item:OrderItem ;
  // As entered. At first what was ordered
  packs:string ;
  isValid:boolean ;
  // Null if the medicine was deleted since
  medicine:Medicine | null ;
  // The stock after adding. Null if it isn't known
  total:number | null ;
}

const NOTHING:Typed = {
  full: '',
  open: '',
} ;

@Injectable()
export class CountStore extends BaseStore {

  private medicines = signal<Medicine[]>( [] ) ;
  private typed = signal<Record<number, Typed>>( {} ) ;

  readonly mode = signal<CountMode>( 'ADD' ) ;
  readonly withUnused = signal( false ) ;

  readonly rows = computed<CountRow[]>(
    () => this.medicines().filter( m => m.inUse || this.withUnused() && m.left > 0 )
              .map( m => this.toRow( m, this.typed()[ m.id ] ?? NOTHING ) ) ) ;

  readonly changed = computed( () => this.rows().filter( r => r.total !== null ) ) ;

  /** If this is set, the page is about what came with it. Null for a normal count. */
  readonly order = signal<Order | null>( null ) ;
  private packs = signal<Record<number, string>>( {} ) ;

  readonly received = computed<ReceivedRow[]>(
    () => ( this.order()?.items ?? [] ).map( i => this.toReceived( i ) ) ) ;
  readonly isReceivedValid = computed(
    () => this.received().length > 0 && this.received().every( r => r.isValid ) ) ;

  // Only the last page that was asked for counts
  private lastRequest = 0 ;

  private toReceived( item:OrderItem ):ReceivedRow {
    const packs = this.packs()[ item.medicineId ] ;
    const medicine = this.medicines().find( m => m.id === item.medicineId ) ?? null ;
    // As the server takes it
    const isValid = /^\d{1,3}$/.test( packs ) ;
    return {
      item,
      packs,
      isValid,
      medicine,
      // The pack may have another size now
      total: isValid && medicine ? medicine.left + +packs * item.packSize : null,
    } ;
  }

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

  /** @param orderId To enter what came with it. Null for a normal count */
  load( orderId:number | null ):Promise<boolean> {
    const request = ++this.lastRequest ;
    this.order.set( null ) ;
    return this.attempt( async () => {
      const [ medicines, order ] = await Promise.all( [
        this.api.getMedicines(),
        orderId === null ? null : this.api.getOrder( orderId ),
      ] ) ;
      if( request !== this.lastRequest ) return ;
      this.medicines.set( medicines ) ;
      this.packs.set( Object.fromEntries(
        ( order?.items ?? [] ).map( i => [ i.medicineId, String( i.ordered ) ] ) ) ) ;
      this.order.set( order ) ;
    } ) ;
  }

  setPacks( medicineId:number, packs:string ) {
    this.packs.update( p => ( { ...p, [ medicineId ]: packs } ) ) ;
  }

  /** Adds what came to the stock, and closes the order. */
  receive( day:Day ):Promise<boolean> {
    return this.attempt( async () => {
      const packs = Object.fromEntries(
        this.received().map( r => [ r.item.medicineId, +r.packs ] ) ) ;
      await this.api.receive( this.order()!.id, day, packs ) ;
    } ) ;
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
