import { computed, Injectable, signal } from '@angular/core' ;
import { packText } from '../../../shared/entities/form' ;
import { Order, OrderKind, Plan, PlanLine } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

@Injectable()
export class PlanStore extends BaseStore {

  readonly plan = signal<Plan | null>( null ) ;
  readonly orders = signal<Order[]>( [] ) ;

  readonly toBuy = computed( () => this.plan()?.lines.filter( l => l.packs > 0 ) ?? [] ) ;
  readonly uncounted = computed( () => this.plan()?.lines.filter( l => !l.counted ).length ?? 0 ) ;

  /** For a message to the pharmacy. */
  readonly list = computed(
    () => this.toBuy().map( l => `${l.name}: ${l.packs} ${packText( l.packs, l )}` ).join( '\n' ) ) ;

  // Clicks can be faster than answers, so only the latest one counts
  private lastRequest = 0 ;

  load( kind:OrderKind ):Promise<boolean> {
    return this.attempt( async () => {
      const [ plan, orders ] = await Promise.all( [ this.api.getPlan( kind ), this.api.getOrders() ] ) ;
      this.plan.set( plan ) ;
      this.orders.set( orders ) ;
    } ) ;
  }

  async changePacks( line:PlanLine, packs:number ):Promise<void> {
    const plan = this.plan() ;
    if( !plan || packs < 0 || !Number.isInteger( packs ) ) return ;
    // At once, so that the next click counts from the new number
    this.plan.set( {
      ...plan,
      lines: plan.lines.map( l => l.medicineId === line.medicineId ? { ...l, packs } : l ),
    } ) ;
    const request = ++this.lastRequest ;
    const isSaved = await this.attempt( async () => {
      const changed = await this.api.changePacks( plan.kind, line.medicineId, packs ) ;
      if( request === this.lastRequest ) {
        this.plan.set( changed ) ;
      }
    } ) ;
    if( !isSaved ) {
      await this.load( plan.kind ) ;
    }
  }

  /** @return The order, or null if it was refused */
  async place():Promise<Order | null> {
    const plan = this.plan()! ;
    const packs = Object.fromEntries( this.toBuy().map( l => [ l.medicineId, l.packs ] ) ) ;
    try {
      return await this.api.place( plan.kind, plan.orderDate, packs ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
      await this.load( plan.kind ) ;
      return null ;
    }
  }
}
