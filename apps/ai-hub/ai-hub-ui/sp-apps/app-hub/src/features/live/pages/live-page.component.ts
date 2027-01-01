import { Component, computed, inject, OnInit } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, choiceColumn, ColumnHeaderComponent, numberColumn,
         PageTitleComponent, PageToolbarComponent, TableView, textColumn,
         ToolbarActionComponent } from '@aster/client-core' ;
import { TierBadgeComponent } from '../../../shared/components/tier-badge.component' ;
import { EndedJob, Hold, LiveModel, RunningJob, WaitingJob } from '../../../shared/entities/hub' ;
import { count, dollars, kindText, seconds, textOf, TIER_NAMES, timeText, whenText } from '../../../shared/entities/words' ;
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
    model: textColumn( m => m.displayName ),
    tier: choiceColumn( m => TIER_NAMES[ m.tier ] ),
    state: textColumn( m => this.stateOf( m ) ),
    running: numberColumn( m => m.running ),
    waiting: numberColumn( m => m.waiting ),
    average: numberColumn( m => m.averageMs, 'seconds', 1000 ),
    today: numberColumn( m => m.today ),
  } ) ;
  protected running = new TableView<RunningJob>( () => this.store.running(), {
    app: textColumn( j => `${j.app} ${j.purpose ?? j.root}` ),
    model: textColumn( j => this.store.nameOf( j.model ) ),
    time: numberColumn( j => this.store.now() - Date.parse( j.since ), 'seconds', 1000 ),
  } ) ;
  protected waiting = new TableView<WaitingJob>( () => this.store.waiting(), {
    app: textColumn( j => `${j.app} ${j.purpose ?? j.root}` ),
    model: textColumn( j => `${this.store.nameOf( j.model )} ${this.waitsFor( j )}`.trim() ),
    time: numberColumn( j => this.store.now() - Date.parse( j.since ), 'seconds', 1000 ),
  } ) ;
  protected ended = new TableView<EndedJob>( () => this.store.ended(), {
    at: textColumn( j => j.at, j => timeText( j.at ) ),
    app: textColumn( j => j.app ),
    purpose: textColumn( j => j.purpose ?? j.root ),
    model: textColumn( j => this.store.nameOf( j.model ) ),
    result: choiceColumn( j => this.resultOf( j ) ),
    took: numberColumn( j => j.elapsedMs, 'seconds', 1000 ),
    tokens: numberColumn( j => j.tokens ),
    cost: numberColumn( j => j.cost, 'dollars' ),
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
