import { DatePipe, DecimalPipe } from '@angular/common' ;
import { Component, computed, effect, inject, signal, untracked } from '@angular/core' ;
import { toSignal } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { DayTimelineComponent, timeOf } from '../components/day-timeline.component' ;
import { FilmPlayerComponent } from '../components/film-player.component' ;
import { StudyStore } from '../state/study.store' ;
import { colorOf, shortName } from '../state/subjects' ;

const HOUR = 3600 ;

/** One day as a film. */
@Component( {
  selector: 'day-page',
  imports: [ AlertsDisplayComponent, DatePipe, DayTimelineComponent, DecimalPipe, FilmPlayerComponent,
             PageTitleComponent, PageToolbarComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './day-page.component.html',
  styleUrls: [ './cinema.css', './day-page.component.css' ]
} )
export class DayPageComponent {

  protected store = inject( StudyStore ) ;
  private params = toSignal( inject( ActivatedRoute ).paramMap, { requireSync: true } ) ;

  protected index = signal( 0 ) ;

  /** Leaves out the images between the sessions, on which little changes. */
  protected skipsBreaks = signal( true ) ;

  protected date = computed( () => this.params().get( 'date' )! ) ;
  protected sessions = computed( () => ( this.store.day()?.sessions ?? [] ).map( session => ( {
    ...session,
    start: timeOf( session.startedAt ),
    // One that ends after midnight goes on until the end of the day
    end: session.endedAt.slice( 0, 10 ) > this.date() ? '240000' : timeOf( session.endedAt ),
    color: colorOf( session.subject ),
    name: session.topic ?? session.type,
    subjectName: shortName( session.subject ),
    minutes: session.seconds / 60,
  } ) ) ) ;
  protected hours = computed(
    () => this.sessions().reduce( ( sum, session ) => sum + session.seconds, 0 ) / HOUR ) ;

  protected shots = computed( () => {
    const day = this.store.day() ;
    if( !day ) return [] ;

    let times = day.times ;
    if( this.skipsBreaks() && day.sessions.length > 0 ) {
      const studied = new Set( day.sessions.flatMap( session => session.images ) ) ;
      // The last one shows how the day ended
      times = times.filter( ( time, i ) =>
        studied.has( `${day.date} ${time}` ) || i === day.times.length - 1 ) ;
    }
    return times.map( time => ( {
      date: day.date,
      time,
    } ) ) ;
  } ) ;

  protected now = computed( () => this.shots()[ this.index() ]?.time ?? null ) ;
  protected current = computed( () => {
    const now = this.now() ;
    return now === null ? null
      : this.sessions().find( session => session.start <= now && now <= session.end ) ?? null ;
  } ) ;

  /** Of the sessions until now. A running one counts as far as it has come. */
  protected hoursUntilNow = computed( () => {
    const now = this.now() ?? '000000' ;
    const seconds = ( time:string ) => Number( time.slice( 0, 2 ) ) * HOUR +
                                       Number( time.slice( 2, 4 ) ) * 60 + Number( time.slice( 4 ) ) ;
    return this.sessions().filter( session => session.start <= now ).reduce(
      ( sum, session ) => sum + ( session.end <= now ? session.seconds
        : Math.min( session.seconds, seconds( now ) - seconds( session.start ) ) ), 0 ) / HOUR ;
  } ) ;

  protected ending = computed( () => this.hours() === 0 ? [] : [
    `${this.hours().toFixed( 1 )} hours`,
    this.sessions().length === 1 ? '1 session' : `${this.sessions().length} sessions`,
  ] ) ;

  constructor() {
    effect( () => {
      const date = this.date() ;
      untracked( () => {
        this.index.set( 0 ) ;
        this.store.loadDay( date ) ;
      } ) ;
    } ) ;
  }

  /** To the first image from then on. */
  protected goTo( time:string ) {
    const at = this.shots().findIndex( shot => shot.time >= time ) ;
    this.index.set( at < 0 ? this.shots().length - 1 : at ) ;
  }

  protected toggleBreaks() {
    const now = this.now() ;
    this.skipsBreaks.update( skips => !skips ) ;
    if( now ) {
      this.goTo( now ) ;
    }
  }
}
