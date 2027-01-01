import { Component, computed, input } from '@angular/core' ;
import { Tier } from '../entities/hub' ;
import { count, TIER_NAMES } from '../entities/words' ;

const TIERS:Tier[] = [ 'LOCAL', 'FREE', 'PAID' ] ;

export interface TierColumn {
  id:string | number ;
  // What the column stands for, such as a day
  label:string ;
  counts:Record<Tier, number> ;
  failed:number ;
}

/** Requests over time, as columns with a part for each tier. */
@Component( {
  selector: 'tier-chart',
  templateUrl: './tier-chart.component.html',
  styleUrl: './tier-chart.component.css'
} )
export class TierChartComponent {

  title = input.required<string>() ;
  columns = input.required<TierColumn[]>() ;
  from = input.required<string>() ;
  to = input.required<string>() ;

  protected readonly tiers = TIERS ;
  protected readonly names = TIER_NAMES ;
  protected readonly count = count ;

  protected bars = computed( () => this.columns().map( c => {
    const used = TIERS.filter( t => c.counts[ t ] > 0 ) ;
    const total = TIERS.reduce( ( sum, t ) => sum + c.counts[ t ], 0 ) ;
    return {
      id: c.id,
      total,
      parts: used.map( t => ( { tier: t, count: c.counts[ t ] } ) ),
      text: `${c.label}: ${total} requests`
            + used.map( t => `, ${c.counts[ t ]} ${TIER_NAMES[ t ].toLowerCase()}` ).join( '' )
            + ( c.failed > 0 ? `. ${c.failed} failed` : '' ),
    } ;
  } ) ) ;

  protected max = computed( () => Math.max( 4, ...this.bars().map( b => b.total ) ) ) ;
}
