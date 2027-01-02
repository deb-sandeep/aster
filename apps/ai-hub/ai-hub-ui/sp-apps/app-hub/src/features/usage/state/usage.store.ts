import { computed, Injectable, signal } from '@angular/core' ;
import { TierColumn } from '../../../shared/components/tier-chart.component' ;
import { Tier, UsageLine, UsageReport } from '../../../shared/entities/hub' ;
import { dayText, daysAgo } from '../../../shared/entities/words' ;
import { BaseStore } from '../../../shared/state/base.store' ;

export interface Total {
  name:string ;
  tier:Tier | null ;
  requests:number ;
  paid:number ;
  failures:number ;
  tokensIn:number ;
  tokensOut:number ;
  audioMs:number ;
  cost:number ;
}

function totals( lines:UsageLine[], nameOf:( line:UsageLine ) => string, withTier:boolean ):Total[] {
  const byName = new Map<string, Total>() ;
  for( const l of lines ) {
    const name = nameOf( l ) ;
    const t = byName.get( name ) ?? {
      name,
      tier: withTier ? l.tier : null,
      requests: 0,
      paid: 0,
      failures: 0,
      tokensIn: 0,
      tokensOut: 0,
      audioMs: 0,
      cost: 0,
    } ;
    t.requests += l.requests ;
    t.paid += l.tier === 'PAID' ? l.requests : 0 ;
    t.failures += l.failures ;
    t.tokensIn += l.tokensIn ;
    t.tokensOut += l.tokensOut ;
    t.audioMs += l.audioMs ;
    t.cost += l.cost ;
    byName.set( name, t ) ;
  }
  return [ ...byName.values() ].sort( ( a, b ) => b.cost - a.cost || b.requests - a.requests ) ;
}

@Injectable()
export class UsageStore extends BaseStore {

  readonly from = signal( daysAgo( 29 ) ) ;
  readonly to = signal( daysAgo( 0 ) ) ;
  readonly app = signal( '' ) ;
  readonly report = signal<UsageReport | null>( null ) ;

  readonly apps = computed( () => [ ...new Set( ( this.report()?.lines ?? [] ).map( l => l.app ) ) ].sort() ) ;
  readonly lines = computed( () => ( this.report()?.lines ?? [] ).filter( l => !this.app() || l.app === this.app() ) ) ;
  readonly whyPaid = computed( () => ( this.report()?.whyPaid ?? [] ).filter( l => !this.app() || l.app === this.app() ) ) ;

  readonly all = computed( () => totals( this.lines(), () => 'All', false )[ 0 ] ?? null ) ;
  readonly byApp = computed( () => totals( this.lines(), l => l.app, false ) ) ;
  readonly byPurpose = computed( () => totals( this.lines(), l => `${l.app}: ${l.purpose || l.root}`, false ) ) ;
  readonly byModel = computed( () => totals( this.lines(), l => l.model, true ) ) ;

  readonly days = computed<TierColumn[]>( () => {
    const columns:TierColumn[] = [] ;
    const day = new Date( `${this.from()}T12:00:00` ) ;
    while( dayText( day ) <= this.to() ) {
      const label = dayText( day ) ;
      const lines = this.lines().filter( l => l.day === label ) ;
      const count = ( tier:Tier ) => lines.filter( l => l.tier === tier ).reduce( ( sum, l ) => sum + l.requests, 0 ) ;
      columns.push( {
        id: label,
        label,
        counts: {
          LOCAL: count( 'LOCAL' ),
          FREE: count( 'FREE' ),
          PAID: count( 'PAID' ),
        },
        failed: lines.reduce( ( sum, l ) => sum + l.failures, 0 ),
      } ) ;
      day.setDate( day.getDate() + 1 ) ;
    }
    return columns ;
  } ) ;

  load():Promise<boolean> {
    return this.attempt( async () => this.report.set( await this.api.getUsage( this.from(), this.to() ) ) ) ;
  }

  setPeriod( from:string, to:string ) {
    // An emptied or reversed field isn't a period yet
    if( !from || !to || from > to ) return ;
    this.from.set( from ) ;
    this.to.set( to ) ;
    this.load() ;
  }
}
