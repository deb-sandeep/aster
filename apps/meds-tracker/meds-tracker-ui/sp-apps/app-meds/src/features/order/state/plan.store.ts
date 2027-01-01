import { computed, Injectable, signal, untracked } from '@angular/core' ;
import { numberColumn, TableView, textColumn } from '@aster/client-core' ;
import { Segment } from '../../../shared/components/timeline.component' ;
import { addMonths, daysBetween, today } from '../../../shared/entities/day' ;
import { packText } from '../../../shared/entities/form' ;
import { Order, OrderKind, Plan, PlanLine } from '../../../shared/entities/meds' ;
import { costOf, discounted, totalOf,
         USUAL_DISCOUNT } from '../../../shared/entities/money' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { dayColumn } from '../../../shared/state/day-column' ;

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

  readonly table = new TableView<OrderRow>( () => this.rows(), {
    name: textColumn( r => r.line.name ),
    left: numberColumn( r => r.line.counted ? r.line.left / r.line.packSize : null, 'packs' ),
    needed: numberColumn( r => r.line.needed / r.line.packSize, 'packs' ),
    packs: numberColumn( r => r.line.packs, 'packs' ),
    cost: numberColumn( r => r.cost, '₹' ),
    lastsUntil: dayColumn( r => r.line.lastsUntil ),
  } ) ;

  // Changes only if medicines come, go or arrive in another order
  private ids = computed( () => this.rows().map( r => r.line.medicineId ).join() ) ;

  private shownIds = computed( () => {
    this.ids() ;
    this.table.sort() ;
    this.table.filters() ;
    const isOnlyToBuy = this.isOnlyToBuy() ;
    return untracked( () => this.table.rows().filter( r => !isOnlyToBuy || r.line.packs > 0 )
                                .map( r => r.line.medicineId ) ) ;
  } ) ;

  /**
   * As they were sorted and filtered. Rows stay where they are while only their
   * values change, or one would jump away from under the button that changes it.
   */
  readonly shownRows = computed<OrderRow[]>( () => {
    const byId = new Map( this.rows().map( r => [ r.line.medicineId, r ] ) ) ;
    return this.shownIds().map( id => byId.get( id )! ) ;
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
    return this.attempt( async () => this.plan.set( await this.api.getPlan( kind ) ) ) ;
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
