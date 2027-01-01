import { Component, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, ToolbarActionComponent } from '@aster/client-core' ;
import { TierBadgeComponent } from '../../../shared/components/tier-badge.component' ;
import { Hold, LiveModel } from '../../../shared/entities/hub' ;
import { count, dollars, kindText, seconds, textOf, timeText, whenText } from '../../../shared/entities/words' ;
import { MinutesChartComponent } from '../components/minutes-chart.component' ;
import { LiveStore } from '../state/live.store' ;

@Component( {
  selector: 'live-page',
  imports: [ AlertsDisplayComponent, MinutesChartComponent, PageTitleComponent, PageToolbarComponent, RouterLink,
             TierBadgeComponent, ToolbarActionComponent ],
  templateUrl: './live-page.component.html',
  styleUrl: './live-page.component.css'
} )
export class LivePageComponent implements OnInit {

  protected store = inject( LiveStore ) ;

  protected readonly count = count ;
  protected readonly dollars = dollars ;
  protected readonly kindText = kindText ;
  protected readonly seconds = seconds ;
  protected readonly textOf = textOf ;
  protected readonly timeText = timeText ;

  ngOnInit() {
    this.store.connect() ;
  }

  protected since( at:string ):string {
    return seconds( Math.max( 0, this.store.now() - Date.parse( at ) ) ) ;
  }

  protected holdText( hold:Hold ):string {
    return `${hold.until ? `Held until ${whenText( hold.until )}` : 'Held'}: ${hold.reason}` ;
  }

  protected stateOf( m:LiveModel ):string {
    if( !m.enabled ) return 'Off' ;
    if( m.passthrough ) return 'Passed through to its fallback' ;
    if( m.hold ) return this.holdText( m.hold ) ;
    if( m.running === 0 ) return 'Ready' ;
    return m.max > 0 && m.running >= m.max ? 'Busy' : 'Working' ;
  }

  protected stateClass( m:LiveModel ):string {
    if( !m.enabled ) return 'off' ;
    return m.passthrough || m.hold ? 'held' : m.running > 0 ? 'working' : 'ready' ;
  }

  protected isRepairable( m:LiveModel ):boolean {
    return m.hold !== null || this.store.groups().some( g => g.name === m.gateway && g.hold !== null ) ;
  }
}
