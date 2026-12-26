import { computed, Injectable, signal } from '@angular/core' ;
import { Segment } from '../../../shared/components/timeline.component' ;
import { addMonths, daysBetween, dayText, today } from '../../../shared/entities/day' ;
import { packText, stockText } from '../../../shared/entities/form' ;
import { Order, OrderKind, OrderState, Plan, PlanLine } from '../../../shared/entities/meds' ;
import { costOf, discounted, moneyFilterText, totalOf,
         USUAL_DISCOUNT } from '../../../shared/entities/money' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { TableView } from '../../../shared/state/table-view' ;

export const STATE_LABELS:Record<OrderState, string> = {
  PLACED: 'On its way',
  RECEIVED: 'Received',
  CANCELLED: 'Cancelled',
} ;

export const KIND_LABELS:Record<OrderKind, string> = {
  MONTHLY: 'Monthly',
  EARLY: 'Early',
} ;

// What the bars show: enough for an order a month ahead that lasts for another one
const BAR_MONTHS = 4 ;

export interface OrderRow {
  line:PlanLine ;
  segments:Segment[] ;
  // Of these packs. Null if the price isn't known
  cost:number | null ;
  // Days left when the next order arrives. Below 0 if it is too short, and null if it lasts very long
  spare:number | null ;
}

@Injectable()
export class PlanStore extends BaseStore {

  readonly plan = signal<Plan | null>( null ) ;
  readonly orders = signal<Order[]>( [] ) ;

  readonly toBuy = computed( () => this.plan()?.lines.filter( l => l.packs > 0 ) ?? [] ) ;
  readonly uncounted = computed( () => this.plan()?.lines.filter( l => !l.counted ).length ?? 0 ) ;

  /** Hides what isn't bought. A row that is changed to 0 stays until the option is set again. */
  readonly isOnlyToBuy = signal( false ) ;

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
      spare: line.lastsUntil === null ? null : daysBetween( plan.mustLastUntil, line.lastsUntil ),
    } ) ) ;
  } ) ;

  readonly table = new TableView<OrderRow>( () => this.rows(), r => r.line.medicineId, {
    name: { value: r => r.line.name },
    left: {
      value: r => r.line.left / r.line.packSize,
      text: r => r.line.counted ? stockText( r.line.left, r.line ) : 'Not counted',
    },
    needed: {
      value: r => r.line.needed / r.line.packSize,
      text: r => stockText( r.line.needed, r.line ),
    },
    packs: { value: r => r.line.packs },
    cost: {
      value: r => r.cost,
      text: r => moneyFilterText( r.cost ),
    },
    lastsUntil: {
      value: r => r.line.lastsUntil,
      text: r => r.line.lastsUntil ? dayText( r.line.lastsUntil ) : 'Over a year',
    },
  }, () => this.isOnlyToBuy() ? r => r.line.packs > 0 : () => true ) ;

  readonly ordersTable = new TableView<Order>( () => this.orders(), o => o.id, {
    placedOn: {
      value: o => o.placedOn,
      text: o => dayText( o.placedOn ),
    },
    kind: { value: o => KIND_LABELS[ o.kind ] },
    state: { value: o => STATE_LABELS[ o.state ] },
  } ) ;

  /** Without the discount. */
  readonly fullCost = computed( () => totalOf( this.rows().map( r => r.cost ) ) ) ;
  readonly cost = computed(
    () => discounted( this.fullCost(), this.plan()?.discountPercent ?? 0 ) ) ;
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
    await this.change(
      {
        ...plan,
        lines: plan.lines.map( l => l.medicineId === line.medicineId ? { ...l, packs } : l ),
      },
      () => this.api.changePacks( plan.kind, line.medicineId, packs ) ) ;
  }

  async changeDiscount( isDiscounted:boolean ):Promise<void> {
    const plan = this.plan() ;
    if( !plan ) return ;
    await this.change(
      {
        ...plan,
        discountPercent: isDiscounted ? USUAL_DISCOUNT : 0,
      },
      () => this.api.changeDiscount( plan.kind, isDiscounted ) ) ;
  }

  /** Shows it at once, so that the next click counts from the new number. */
  private async change( expected:Plan, save:() => Promise<Plan> ):Promise<void> {
    this.plan.set( expected ) ;
    const request = ++this.lastRequest ;
    const isSaved = await this.attempt( async () => {
      const changed = await save() ;
      if( request === this.lastRequest ) {
        this.plan.set( changed ) ;
      }
    } ) ;
    if( !isSaved ) {
      await this.load( expected.kind ) ;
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
