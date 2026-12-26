import { computed, Injectable, signal } from '@angular/core' ;
import { addMonths, daysBetween, mondays, monthStarts } from '../../../shared/entities/day' ;
import { Day, Medicine, Overview } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;

// What the bars show
const BAR_MONTHS = 3 ;

/** A line across the bars. */
interface Mark {
  day:Day ;
  percent:number ;
}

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

  private lastDay = computed( () => {
    const o = this.overview() ;
    return o ? addMonths( o.today, BAR_MONTHS ) : null ;
  } ) ;

  readonly weeks = computed( () => this.marksOf( mondays ) ) ;
  readonly months = computed( () => this.marksOf( monthStarts ) ) ;

  /** From the next order until it can arrive. */
  readonly delivery = computed( () => {
    const next = this.overview()?.next ;
    const left = this.percentOf( next?.buyOn ?? null ) ;
    return {
      left,
      width: this.percentOf( next?.arrivesOn ?? null ) - left,
    } ;
  } ) ;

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
    const last = this.lastDay() ;
    if( !o || !last || day === null ) return 100 ;
    return Math.min( 100, daysBetween( o.today, day ) * 100 / daysBetween( o.today, last ) ) ;
  }

  private marksOf( days:( from:Day, to:Day ) => Day[] ):Mark[] {
    const o = this.overview() ;
    const last = this.lastDay() ;
    if( !o || !last ) return [] ;
    return days( o.today, last ).map( day => ( {
      day,
      percent: this.percentOf( day ),
    } ) ) ;
  }
}
