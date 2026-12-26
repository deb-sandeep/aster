import { computed, Injectable, signal } from '@angular/core' ;
import { amountText, packName, packText } from '../../../shared/entities/form' ;
import { MonthlyNeed } from '../../../shared/entities/meds' ;
import { costOf, moneyFilterText, totalOf } from '../../../shared/entities/money' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { TableView } from '../../../shared/state/table-view' ;

export interface NeedRow {
  need:MonthlyNeed ;
  // Can be a part of one, since the rest lasts into the next month
  packs:number ;
  // Null if the price isn't known
  cost:number | null ;
}

/** Such as '4.3 strips'. */
export function packsText( row:NeedRow ):string {
  const packs = Math.round( row.packs * 10 ) / 10 ;
  return packs === 0 ? 'under 0.1' : `${packs} ${packName( row.need.packType, packs )}` ;
}

@Injectable()
export class NeedStore extends BaseStore {

  // Null until it is loaded
  private needs = signal<MonthlyNeed[] | null>( null ) ;

  readonly isLoaded = computed( () => this.needs() !== null ) ;

  readonly rows = computed<NeedRow[]>( () => ( this.needs() ?? [] ).map( need => {
    const packs = need.amount / need.packSize ;
    return {
      need,
      packs,
      cost: costOf( need.packPrice, packs ),
    } ;
  } ) ) ;

  readonly table = new TableView<NeedRow>( () => this.rows(), r => r.need.medicineId, {
    name: {
      value: r => r.need.name,
      text: r => `${r.need.name} ${packText( 1, r.need )}`,
    },
    takenBy: { value: r => r.need.takenBy.join( ', ' ) },
    amount: {
      value: r => r.need.amount,
      text: r => amountText( r.need.amount, r.need.form ),
    },
    packs: {
      value: r => r.packs,
      text: r => packsText( r ),
    },
    price: {
      value: r => r.need.packPrice,
      text: r => moneyFilterText( r.need.packPrice ),
    },
    cost: {
      value: r => r.cost,
      text: r => moneyFilterText( r.cost ),
    },
  } ) ;

  /** Of the rows that are shown. */
  readonly cost = computed( () => totalOf( this.table.rows().map( r => r.cost ) ) ) ;
  readonly unpriced = computed( () => this.rows().filter( r => r.cost === null ).length ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.needs.set( await this.api.getMonthlyNeeds() ) ) ;
  }
}
