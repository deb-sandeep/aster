import { Injectable, signal } from '@angular/core' ;
import { Day, Order } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

@Injectable()
export class OrderStore extends BaseStore {

  readonly order = signal<Order | null>( null ) ;
  // What came, by medicine. At first what was ordered
  readonly received = signal<Record<number, number>>( {} ) ;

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
