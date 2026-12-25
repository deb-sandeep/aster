import { DatePipe } from '@angular/common' ;
import { Component, computed, effect, inject, signal, untracked } from '@angular/core' ;
import { toSignal } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { Screenshot } from '../api/screenshot-api.service' ;
import { HourTableComponent } from '../components/hour-table.component' ;
import { ImageGridComponent } from '../components/image-grid.component' ;
import { ImageViewerComponent } from '../components/image-viewer.component' ;
import { byHour, weeksOf } from '../state/calendar' ;
import { ScreenshotsStore } from '../state/screenshots.store' ;

@Component( {
  selector: 'week-page',
  imports: [ AlertsDisplayComponent, DatePipe, HourTableComponent, ImageGridComponent, ImageViewerComponent,
             PageTitleComponent, PageToolbarComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './week-page.component.html',
  styleUrls: [ './browse-page.css', './week-page.component.css' ]
} )
export class WeekPageComponent {

  protected store = inject( ScreenshotsStore ) ;
  private router = inject( Router ) ;
  private route = inject( ActivatedRoute ) ;
  private params = toSignal( this.route.paramMap, { requireSync: true } ) ;
  private query = toSignal( this.route.queryParamMap, { requireSync: true } ) ;

  protected monthName = computed( () => this.params().get( 'month' )! ) ;
  protected weekNumber = computed( () => Number( this.params().get( 'week' ) ) ) ;

  /** The hour in the address, like 2026-01-31T14. */
  protected selectedHour = computed( () => this.query().get( 'at' ) ) ;

  /** Position of the enlarged image in the hour. */
  protected enlarged = signal<number | null>( null ) ;

  protected dates = computed( () => {
    const week = weeksOf( this.monthName() )[ this.weekNumber() - 1 ] ?? [] ;
    return week.filter( day => day.inMonth ).map( day => day.date ) ;
  } ) ;

  /** Every hour of the week that has screenshots, in order. */
  protected hours = computed( () => this.dates().flatMap( date =>
    Object.keys( byHour( this.store.month()?.days[ date ] ?? [] ) ).sort().map( hour => `${date}T${hour}` ) ) ) ;
  private position = computed( () => this.hours().indexOf( this.selectedHour() ?? '' ) ) ;
  protected previousHour = computed( () => this.hours()[ this.position() - 1 ] ?? null ) ;
  protected nextHour = computed(
    () => this.position() < 0 ? null : this.hours()[ this.position() + 1 ] ?? null ) ;

  /** Of the selected hour. */
  protected shots = computed<Screenshot[]>( () => {
    const [ date, hour ] = ( this.selectedHour() ?? '' ).split( 'T' ) ;
    const times = this.store.month()?.days[ date ] ?? [] ;
    return hour ? times.filter( t => t.startsWith( hour ) ).map( time => ( { date, time } ) ) : [] ;
  } ) ;

  protected weekCount = computed( () => weeksOf( this.monthName() ).length ) ;

  constructor() {
    effect( () => {
      const month = this.monthName() ;
      untracked( () => this.store.loadMonth( month ) ) ;
    } ) ;
    effect( () => {
      this.selectedHour() ;
      this.enlarged.set( null ) ;
    } ) ;
  }

  protected refresh() {
    this.store.loadMonth( this.monthName() ) ;
  }

  protected openHour( at:string | null ) {
    this.router.navigate( [], {
      relativeTo: this.route,
      queryParams: { at },
    } ) ;
  }
}
