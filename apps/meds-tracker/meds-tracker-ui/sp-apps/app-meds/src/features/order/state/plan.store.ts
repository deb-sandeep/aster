import { computed, Injectable, signal } from '@angular/core' ;
import { Segment } from '../../../shared/components/timeline.component' ;
import { addMonths, daysBetween, today } from '../../../shared/entities/day' ;
import { packText } from '../../../shared/entities/form' ;
import { Order, OrderKind, Plan, PlanLine } from '../../../shared/entities/meds' ;
import { costOf, totalOf } from '../../../shared/entities/money' ;
import { BaseStore } from '../../../shared/state/base.store' ;

// What the bars show: enough for an order a month ahead that lasts for another one
const BAR_MONTHS = 4 ;

export interface OrderRow {
  line:PlanLine ;
  segments:Segment[] ;
  // Of these packs. Null if the price isn't known
  cost:number | null ;
  // Days that it lasts longer than needed. Below 0 if it is too short, and null if it lasts very long
  spare:number | null ;
}

@Injectable()
export class PlanStore extends BaseStore {

  readonly plan = signal<Plan | null>( null ) ;
  readonly orders = signal<Order[]>( [] ) ;

  readonly toBuy = computed( () => this.plan()?.lines.filter( l => l.packs > 0 ) ?? [] ) ;
  readonly uncounted = computed( () => this.plan()?.lines.filter( l => !l.counted ).length ?? 0 ) ;

  readonly firstDay = today() ;
  readonly lastDay = addMonths( this.firstDay, BAR_MONTHS ) ;

  /** The order after this one. Everything should last until it has arrived. */
  readonly nextOrder = computed( () => {
    const plan = this.plan() ;
    if( !plan ) return null ;
    // An early order only has to reach the monthly one
    return plan.kind === 'EARLY' ? plan.orderDate : addMonths( plan.orderDate, 1 ) ;
  } ) ;

  readonly rows = computed<OrderRow[]>( () => {
    const plan = this.plan() ;
    if( !plan ) return [] ;
    return plan.lines.map( line => ( {
      line,
      segments: this.segmentsOf( line, plan ),
      cost: costOf( line.packPrice, line.packs ),
      spare: line.lastsUntil === null ? null : daysBetween( plan.coversUntil, line.lastsUntil ),
    } ) ) ;
  } ) ;

  readonly cost = computed( () => totalOf( this.rows().map( r => r.cost ) ) ) ;
  /** What is bought, but isn't in the cost. */
  readonly unpriced = computed( () => this.toBuy().filter( l => l.packPrice === null ) ) ;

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

  private segmentsOf( line:PlanLine, plan:Plan ):Segment[] {
    const segments:Segment[] = [
      {
        kind: 'STOCK',
        from: this.firstDay,
        to: line.runsOut,
        title: 'Your stock, with what is on its way',
      },
    ] ;
    if( line.runsOut !== null ) {
      const hasGap = line.runsOut < plan.arrivesOn ;
      if( hasGap && line.counted ) {
        segments.push( {
          kind: 'GAP',
          from: line.runsOut,
          to: plan.arrivesOn,
          title: 'Nothing left until the order arrives',
        } ) ;
      }
      if( line.packs > 0 ) {
        segments.push( {
          kind: 'ORDER',
          from: hasGap ? plan.arrivesOn : line.runsOut,
          to: line.lastsUntil,
          title: 'This order',
        } ) ;
      }
    }
    segments.push( {
      kind: 'GOAL',
      from: this.nextOrder()!,
      to: plan.coversUntil,
      title: 'Next order day, with delivery and margin',
    } ) ;
    return segments ;
  }
}
