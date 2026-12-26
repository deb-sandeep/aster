import { computed, Injectable, signal } from '@angular/core' ;
import { Segment } from '../../../shared/components/timeline.component' ;
import { addMonths, daysBetween, dayText } from '../../../shared/entities/day' ;
import { stockText } from '../../../shared/entities/form' ;
import { Medicine, Overview } from '../../../shared/entities/meds' ;
import { BaseStore } from '../../../shared/state/base.store' ;
import { TableView } from '../../../shared/state/table-view' ;

// What the bars show
const BAR_MONTHS = 3 ;

export interface ForecastRow {
  medicine:Medicine ;
  takenBy:string ;
  segments:Segment[] ;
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

  readonly lastDay = computed( () => {
    const o = this.overview() ;
    return o ? addMonths( o.today, BAR_MONTHS ) : '' ;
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
              segments: this.segmentsOf( m, o ),
            } ) ) ;
  } ) ;

  readonly isAnythingOnTheWay = computed(
    () => this.rows().some( r => r.medicine.nextArrival !== null ) ) ;

  readonly table = new TableView<ForecastRow>( () => this.rows(), r => r.medicine.id, {
    name: { value: r => r.medicine.name },
    takenBy: { value: r => r.takenBy },
    left: {
      value: r => r.medicine.left / r.medicine.packSize,
      text: r => stockText( r.medicine.left, r.medicine ),
    },
    runsOut: {
      value: r => r.medicine.runsOut,
      text: r => r.medicine.runsOut ? dayText( r.medicine.runsOut ) : 'In over a year',
    },
  } ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.overview.set( await this.api.getOverview() ) ) ;
  }

  private segmentsOf( medicine:Medicine, o:Overview ):Segment[] {
    const { runsOut, stockRunsOut, nextArrival, runsOutAfterArrival } = medicine ;
    const isShort = runsOut !== null && runsOut < o.next.arrivesOn ;
    const hasGap = nextArrival !== null && stockRunsOut !== null && stockRunsOut < nextArrival ;
    const segments:Segment[] = [
      {
        // With a gap, that is the red part
        kind: isShort && !hasGap ? 'SHORT' : 'STOCK',
        from: o.today,
        to: stockRunsOut,
        title: 'Stock',
      },
    ] ;
    if( hasGap ) {
      segments.push( {
        kind: 'GAP',
        from: stockRunsOut,
        to: nextArrival,
        title: 'Nothing left until the order arrives',
      } ) ;
    }
    if( nextArrival !== null && stockRunsOut !== null ) {
      segments.push( {
        kind: 'PLACED',
        from: hasGap ? nextArrival : stockRunsOut,
        to: runsOutAfterArrival,
        title: 'Ordered, but not here yet',
      } ) ;
    }
    return [
      ...segments,
      {
        kind: 'GOAL',
        from: o.next.buyOn,
        to: o.next.arrivesOn,
        title: 'From the next order until it can arrive',
      },
    ] ;
  }
}
