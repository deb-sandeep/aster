import { computed, Injectable, signal } from '@angular/core' ;
import { packText } from '../../../shared/entities/form' ;
import { Day, Order, OrderItem } from '../../../shared/entities/meds' ;
import { costOf, discounted, moneyFilterText, totalOf } from '../../../shared/entities/money' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { TableView } from '../../../shared/state/table-view' ;

@Injectable()
export class OrderStore extends BaseStore {

  readonly order = signal<Order | null>( null ) ;
  // What came, by medicine. At first what was ordered
  readonly received = signal<Record<number, number>>( {} ) ;

  readonly items = computed( () => this.order()?.items ?? [] ) ;
  /** Without the discount. */
  readonly fullCost = computed(
    () => totalOf( this.items().map( i => this.costOfItem( i ) ) ) ) ;
  readonly cost = computed(
    () => discounted( this.fullCost(), this.order()?.discountPercent ?? 0 ) ) ;
  readonly isPriceMissing = computed( () => this.items().some( i => i.packPrice === null ) ) ;

  readonly table = new TableView<OrderItem>( () => this.items(), i => i.medicineId, {
    name: { value: i => i.name },
    ordered: {
      value: i => i.ordered,
      text: i => `${i.ordered} ${packText( i.ordered, i )}`,
    },
    came: { value: i => this.cameOf( i ) },
    cost: {
      value: i => this.costOfItem( i ),
      text: i => moneyFilterText( this.costOfItem( i ) ),
    },
  } ) ;

  private cameOf( item:OrderItem ):number {
    return this.order()?.state === 'PLACED' ? this.received()[ item.medicineId ]
                                            : item.received ?? 0 ;
  }

  /** Of what came, or of what was ordered until that is known. */
  costOfItem( item:OrderItem ):number | null {
    return costOf( item.packPrice, item.received ?? item.ordered ) ;
  }

  load( id:number ):Promise<boolean> {
    return this.attempt( async () => this.show( await this.api.getOrder( id ) ) ) ;
  }

  private show( order:Order ) {
    this.order.set( order ) ;
    this.received.set( Object.fromEntries( order.items.map( i => [ i.medicineId, i.ordered ] ) ) ) ;
  }

  setReceived( medicineId:number, packs:number ) {
    this.received.update( r => ( { ...r, [ medicineId ]: packs } ) ) ;
  }

  receive( day:Day ):Promise<boolean> {
    return this.attempt(
      async () => this.show( await this.api.receive( this.order()!.id, day, this.received() ) ) ) ;
  }

  cancel():Promise<boolean> {
    return this.attempt( async () => this.show( await this.api.cancelOrder( this.order()!.id ) ) ) ;
  }
}
