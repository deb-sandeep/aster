import { computed, Injectable, signal } from '@angular/core' ;
import { dayText } from '../../../shared/entities/day' ;
import { packText } from '../../../shared/entities/form' ;
import { Order, OrderItem, OrderState } from '../../../shared/entities/meds' ;
import { costOf, discounted, moneyFilterText, totalOf } from '../../../shared/entities/money' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { TableView } from '../../../shared/state/table-view' ;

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

  readonly table = new TableView<PlacedRow>( () => this.rows(), r => r.order.id, {
    placedOn: {
      value: r => r.order.placedOn,
      text: r => dayText( r.order.placedOn ) + ( r.order.kind === 'EARLY' ? ' Early' : '' ),
    },
    medicines: { value: r => r.order.items.length },
    cost: {
      value: r => r.cost,
      text: r => moneyFilterText( r.cost ),
    },
    state: { value: r => STATE_LABELS[ r.order.state ] },
  } ) ;

  readonly itemsTable = new TableView<OrderItem>(
    () => this.selected()?.order.items ?? [], i => i.medicineId, {
      name: { value: i => i.name },
      ordered: {
        value: i => i.ordered,
        text: i => `${i.ordered} ${packText( i.ordered, i )}`,
      },
      came: { value: i => i.received },
      cost: {
        value: i => costOfItem( i ),
        text: i => moneyFilterText( costOfItem( i ) ),
      },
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
