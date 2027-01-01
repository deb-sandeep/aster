import { Component, computed, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, ToolbarActionComponent } from '@aster/client-core' ;
import { ColumnHeaderComponent } from '../../../shared/components/column-header.component' ;
import { TierBadgeComponent } from '../../../shared/components/tier-badge.component' ;
import { EndedJob, Hold, LiveModel, RunningJob, WaitingJob } from '../../../shared/entities/hub' ;
import { count, dollars, kindText, seconds, textOf, TIER_NAMES, timeText, whenText } from '../../../shared/entities/words' ;
import { choice, number, TableView, text } from '../../../shared/state/table-view' ;
import { MinutesChartComponent } from '../components/minutes-chart.component' ;
import { LiveStore } from '../state/live.store' ;

@Component( {
  selector: 'live-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, MinutesChartComponent, PageTitleComponent, PageToolbarComponent,
             RouterLink, TierBadgeComponent, ToolbarActionComponent ],
  templateUrl: './live-page.component.html',
  styleUrl: './live-page.component.css'
} )
export class LivePageComponent implements OnInit {

  protected store = inject( LiveStore ) ;

  protected models = new TableView<LiveModel>( () => this.store.view()?.models ?? [], {
    model: text( m => m.displayName ),
    tier: choice( m => TIER_NAMES[ m.tier ] ),
    state: text( m => this.stateOf( m ) ),
    running: number( m => m.running ),
    waiting: number( m => m.waiting ),
    average: number( m => m.averageMs, 'seconds', 1000 ),
    today: number( m => m.today ),
  } ) ;
  protected running = new TableView<RunningJob>( () => this.store.running(), {
    app: text( j => `${j.app} ${j.purpose ?? j.root}` ),
    model: text( j => this.store.nameOf( j.model ) ),
    time: number( j => this.store.now() - Date.parse( j.since ), 'seconds', 1000 ),
  } ) ;
  protected waiting = new TableView<WaitingJob>( () => this.store.waiting(), {
    app: text( j => `${j.app} ${j.purpose ?? j.root}` ),
    model: text( j => `${this.store.nameOf( j.model )} ${this.waitsFor( j )}`.trim() ),
    time: number( j => this.store.now() - Date.parse( j.since ), 'seconds', 1000 ),
  } ) ;
  protected ended = new TableView<EndedJob>( () => this.store.ended(), {
    at: text( j => j.at, j => timeText( j.at ) ),
    app: text( j => j.app ),
    purpose: text( j => j.purpose ?? j.root ),
    model: text( j => this.store.nameOf( j.model ) ),
    result: choice( j => this.resultOf( j ) ),
    took: number( j => j.elapsedMs, 'seconds', 1000 ),
    tokens: number( j => j.tokens ),
    cost: number( j => j.cost, 'dollars' ),
  } ) ;

  // Models stay with their gateway, whatever they are sorted by
  protected groups = computed( () => {
    const shown = this.models.rows() ;
    return this.store.groups().map( g => ( {
      ...g,
      models: shown.filter( m => m.gateway === g.name ),
    } ) ).filter( g => g.models.length > 0 || !this.models.isFiltered() ) ;
  } ) ;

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

  protected waitsFor( j:WaitingJob ):string {
    const due = j.due === 'NOW' ? '' : `needed ${j.due.toLowerCase()}` ;
    return `${j.held ? kindText( j.held ) : ''} ${due}`.trim() ;
  }

  protected resultOf( j:EndedJob ):string {
    return j.fromCache ? 'From the cache' : j.state === 'DONE' ? 'OK' : j.state.toLowerCase() ;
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
