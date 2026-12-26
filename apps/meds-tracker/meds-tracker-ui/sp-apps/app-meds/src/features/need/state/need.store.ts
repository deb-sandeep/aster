import { computed, Injectable, signal } from '@angular/core' ;
import { MonthlyNeed } from '../../../shared/entities/meds' ;
import { costOf, totalOf } from '../../../shared/entities/money' ;
import { BaseStore } from '../../../shared/state/base.store' ;

export interface NeedRow {
  need:MonthlyNeed ;
  // Can be a part of one, since the rest lasts into the next month
  packs:number ;
  // Null if the price isn't known
  cost:number | null ;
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

  readonly cost = computed( () => totalOf( this.rows().map( r => r.cost ) ) ) ;
  readonly unpriced = computed( () => this.rows().filter( r => r.cost === null ).length ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.needs.set( await this.api.getMonthlyNeeds() ) ) ;
  }
}
