import { computed, Injectable, signal } from '@angular/core' ;
import { daysBetween } from '../../../shared/entities/day' ;
import { Day, Medicine, Overview } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

// What the bars show. Orders keep the stock well below it
const BAR_DAYS = 60 ;

export interface ForecastRow {
  medicine:Medicine ;
  takenBy:string ;
  // Of the bar's full width
  percent:number ;
  // It runs out before the next order can arrive
  tooShort:boolean ;
}

@Injectable()
export class OverviewStore extends BaseStore {

  readonly overview = signal<Overview | null>( null ) ;

  readonly toBuy = computed(
    () => this.overview()?.next.lines.filter( l => l.packs > 0 ).length ?? 0 ) ;

  readonly uncounted = computed(
    () => this.overview()?.medicines.filter( m => m.inUse && !m.counted ).length ?? 0 ) ;

  readonly isSetUp = computed( () => {
    const o = this.overview() ;
    return !!o && o.people > 0 && o.medicines.length > 0 && o.regimens > 0 && this.uncounted() === 0 ;
  } ) ;

  readonly daysToOrder = computed( () => {
    const o = this.overview() ;
    return o ? daysBetween( o.today, o.next.orderDate ) : 0 ;
  } ) ;

  readonly orderMark = computed( () => this.percentOf( this.overview()?.next.buyOn ?? null ) ) ;
  readonly arrivalMark = computed( () => this.percentOf( this.overview()?.next.arrivesOn ?? null ) ) ;

  /** The soonest to run out comes first. */
  readonly rows = computed<ForecastRow[]>( () => {
    const o = this.overview() ;
    if( !o ) return [] ;
    return o.medicines.filter( m => m.inUse && m.counted )
            .sort( ( a, b ) => ( a.runsOut ?? '9999' ).localeCompare( b.runsOut ?? '9999' ) )
            .map( m => ( {
              medicine: m,
              takenBy: ( o.takenBy[ m.id ] ?? [] ).join( ', ' ),
              percent: this.percentOf( m.runsOut ),
              tooShort: m.runsOut !== null && m.runsOut < o.next.arrivesOn,
            } ) ) ;
  } ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.overview.set( await this.api.getOverview() ) ) ;
  }

  private percentOf( day:Day | null ):number {
    const o = this.overview() ;
    if( !o || day === null ) return 100 ;
    return Math.min( 100, daysBetween( o.today, day ) * 100 / BAR_DAYS ) ;
  }
}
