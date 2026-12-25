import { DatePipe, DecimalPipe } from '@angular/common' ;
import { Component, computed, inject, OnInit } from '@angular/core' ;
import { toSignal } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { MonthCalendarComponent } from '../components/month-calendar.component' ;
import { StudyStore } from '../state/study.store' ;
import { colorOf, shortName } from '../state/subjects' ;

const HOUR = 3600 ;

@Component( {
  selector: 'month-page',
  imports: [ AlertsDisplayComponent, DatePipe, DecimalPipe, MonthCalendarComponent, PageTitleComponent,
             PageToolbarComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './month-page.component.html',
  styleUrl: './cinema.css'
} )
export class MonthPageComponent implements OnInit {

  protected store = inject( StudyStore ) ;
  private params = toSignal( inject( ActivatedRoute ).paramMap, { requireSync: true } ) ;

  protected month = computed( () => this.params().get( 'month' )! ) ;
  protected days = computed( () => ( this.store.journey()?.days ?? [] )
    .filter( day => day.date.startsWith( this.month() ) ) ) ;
  protected hours = computed(
    () => this.days().reduce( ( sum, day ) => sum + day.seconds, 0 ) / HOUR ) ;
  protected studyDays = computed( () => this.days().filter( day => day.seconds > 0 ).length ) ;

  protected previous = computed( () => this.neighbour( -1 ) ) ;
  protected next = computed( () => this.neighbour( 1 ) ) ;

  protected subjects = computed( () => {
    const hours = new Map<string, number>() ;
    for( const day of this.days() ) {
      for( const [ subject, seconds ] of Object.entries( day.subjects ) ) {
        hours.set( subject, ( hours.get( subject ) ?? 0 ) + seconds / HOUR ) ;
      }
    }
    return [ ...hours ].sort( ( a, b ) => b[ 1 ] - a[ 1 ] ).map( ( [ subject, sum ] ) => ( {
      name: shortName( subject ),
      color: colorOf( subject ),
      hours: sum,
    } ) ) ;
  } ) ;

  ngOnInit() {
    this.store.loadJourney() ;
  }

  private neighbour( offset:number ):string | null {
    const months = this.store.months() ;
    const at = months.indexOf( this.month() ) ;
    return at < 0 ? null : months[ at + offset ] ?? null ;
  }
}
