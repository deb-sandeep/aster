import { computed, Injectable, signal } from '@angular/core' ;
import { choiceColumn, numberColumn, TableView, textColumn } from '@aster/client-core' ;
import { Order, OrderItem, OrderState } from '../../../shared/entities/meds' ;
import { costOf, discounted, totalOf } from '../../../shared/entities/money' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { dayColumn } from '../../../shared/state/day-column' ;

export const STATE_LABELS:Record<OrderState, string> = {
  PLACED: 'On its way',
  RECEIVED: 'Received',
  CANCELLED: 'Cancelled',
} ;

export interface PlacedRow {
  order:Order ;
  // Without the discount
  fullCost:number ;
  cost:number ;
  // Of some medicine, so that the cost is without it
  isPriceMissing:boolean ;
}

/** Of what came, or of what was ordered until that is known. */
export function costOfItem( item:OrderItem ):number | null {
  return costOf( item.packPrice, item.received ?? item.ordered ) ;
}

function toRow( order:Order ):PlacedRow {
  const fullCost = totalOf( order.items.map( costOfItem ) ) ;
  return {
    order,
    fullCost,
    cost: discounted( fullCost, order.discountPercent ),
    isPriceMissing: order.items.some( i => i.packPrice === null ),
  } ;
}

/** The orders that were placed, and the one whose details are shown. */
@Injectable()
export class OrdersStore extends BaseStore {

  // Null until they are loaded
  private orders = signal<Order[] | null>( null ) ;

  /** Null for the newest. */
  readonly chosenId = signal<number | null>( null ) ;

  readonly isLoaded = computed( () => this.orders() !== null ) ;
  readonly rows = computed( () => ( this.orders() ?? [] ).map( toRow ) ) ;
  readonly selected = computed<PlacedRow | null>(
    () => this.rows().find( r => r.order.id === this.chosenId() ) ?? this.rows()[ 0 ] ?? null ) ;

  readonly table = new TableView<PlacedRow>( () => this.rows(), {
    placedOn: dayColumn( r => r.order.placedOn ),
    medicines: numberColumn( r => r.order.items.length ),
    cost: numberColumn( r => r.cost, '₹' ),
    state: choiceColumn( r => STATE_LABELS[ r.order.state ] ),
  } ) ;

  readonly itemsTable = new TableView<OrderItem>(
    () => this.selected()?.order.items ?? [], {
      name: textColumn( i => i.name ),
      ordered: numberColumn( i => i.ordered, 'packs' ),
      came: numberColumn( i => i.received, 'packs' ),
      cost: numberColumn( costOfItem, '₹' ),
    } ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.orders.set( await this.api.getOrders() ) ) ;
  }

  async cancel( id:number ):Promise<void> {
    const isCancelled = await this.attempt( async () => {
      const changed = await this.api.cancelOrder( id ) ;
      this.orders.update( orders => orders!.map( o => o.id === id ? changed : o ) ) ;
    } ) ;
    if( !isCancelled ) {
      // It may have been closed elsewhere
      await this.load() ;
    }
  }
}
