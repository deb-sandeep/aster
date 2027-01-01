import { Component, computed, input } from '@angular/core' ;
import { TierChartComponent, TierColumn } from '../../../shared/components/tier-chart.component' ;
import { Minute } from '../../../shared/entities/hub' ;
import { timeText } from '../../../shared/entities/words' ;

const MINUTES = 60 ;
const MINUTE_MS = 60_000 ;

/** Requests to models in each minute of the last hour. */
@Component( {
  selector: 'minutes-chart',
  imports: [ TierChartComponent ],
  template: `
    <tier-chart title="Requests per minute, last hour"
                from="60 minutes ago"
                to="Now"
                [columns]="columns()"></tier-chart>
  `
} )
export class MinutesChartComponent {

  minutes = input.required<Minute[]>() ;
  // In milliseconds
  now = input.required<number>() ;

  private lastMinute = computed( () => Math.floor( this.now() / MINUTE_MS ) * MINUTE_MS ) ;

  private byTime = computed( () => new Map( this.minutes().map( m => [ Date.parse( m.minute ), m ] ) ) ) ;

  protected columns = computed<TierColumn[]>( () => Array.from( { length: MINUTES }, ( _, i ) => {
    const at = this.lastMinute() - ( MINUTES - 1 - i ) * MINUTE_MS ;
    const m = this.byTime().get( at ) ;
    return {
      id: at,
      label: timeText( new Date( at ).toISOString() ).slice( 0, 5 ),
      counts: {
        LOCAL: m?.onLocal ?? 0,
        FREE: m?.free ?? 0,
        PAID: m?.paid ?? 0,
      },
      failed: m?.failed ?? 0,
    } ;
  } ) ) ;
}
