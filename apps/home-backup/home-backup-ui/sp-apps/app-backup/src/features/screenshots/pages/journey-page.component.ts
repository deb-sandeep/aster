import { DatePipe, DecimalPipe } from '@angular/common' ;
import { Component, computed, effect, inject, OnInit, signal } from '@angular/core' ;
import { toSignal } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, Router, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ScreenshotApiService } from '../api/screenshot-api.service' ;
import { Milestone, MilestoneKind } from '../api/study-api.service' ;
import { FilmPlayerComponent } from '../components/film-player.component' ;
import { StudyHeatmapComponent } from '../components/study-heatmap.component' ;
import { plusMonths } from '../state/calendar' ;
import { StudyStore } from '../state/study.store' ;
import { colorOf, orderOf, shortName } from '../state/subjects' ;

const HOUR = 3600 ;
const NEXT_GOAL = 500 ;
// The film takes about a minute
const FILM_SECONDS = 60 ;
// Of each subject
const TOPICS_AT_FIRST = 8 ;

const TITLES:Record<MilestoneKind, string> = {
  CURRENT_STREAK: 'The streak right now',
  LONGEST_STREAK: 'The longest streak',
  HARDEST_DAY: 'The hardest day',
  HARDEST_WEEK: 'The hardest seven days',
  TOTAL_HOURS: 'The last big number',
} ;

/** The whole story: a film with one image a day, and everything that leads into it. */
@Component( {
  selector: 'journey-page',
  imports: [ AlertsDisplayComponent, DatePipe, DecimalPipe, FilmPlayerComponent, PageTitleComponent,
             PageToolbarComponent, RouterLink, StudyHeatmapComponent, ToolbarActionComponent ],
  templateUrl: './journey-page.component.html',
  styleUrls: [ './cinema.css', './journey-page.component.css' ]
} )
export class JourneyPageComponent implements OnInit {

  protected store = inject( StudyStore ) ;
  private api = inject( ScreenshotApiService ) ;
  private router = inject( Router ) ;
  private query = toSignal( inject( ActivatedRoute ).queryParamMap, { requireSync: true } ) ;

  protected index = signal( 0 ) ;
  protected showAllTopics = signal( false ) ;

  /** Only a part of the film, such as a streak. The dates are in the address. */
  protected range = computed( () => {
    const from = this.query().get( 'from' ) ;
    const to = this.query().get( 'to' ) ;
    return from && to ? { from, to } : null ;
  } ) ;

  /** The days of the film: those with an image. */
  protected scenes = computed( () => {
    const range = this.range() ;
    const until = new Map( this.store.hoursUntil().map( day => [ day.date, day.hours ] ) ) ;
    return ( this.store.journey()?.days ?? [] )
      .filter( day => day.image && ( !range || day.date >= range.from && day.date <= range.to ) )
      .map( day => ( {
        date: day.date,
        time: day.image!,
        hours: day.seconds / HOUR,
        total: until.get( day.date ) ?? 0,
      } ) ) ;
  } ) ;
  protected scene = computed( () => this.scenes()[ this.index() ] ?? null ) ;

  protected speed = computed( () => {
    const wanted = this.scenes().length / FILM_SECONDS ;
    return [ 2, 4, 8, 12 ].find( speed => speed >= wanted ) ?? 12 ;
  } ) ;

  /** One for each month, in two shades, so that the months can be told apart. */
  protected chapters = computed( () => {
    const chapters:{ at:number ; label:string ; color:string ; month:string }[] = [] ;
    this.scenes().forEach( ( scene, at ) => {
      const month = scene.date.slice( 0, 7 ) ;
      if( chapters.at( -1 )?.month === month ) return ;
      chapters.push( {
        at,
        month,
        label: new Date( `${month}-01T00:00` ).toLocaleDateString( undefined, {
          month: 'long',
          year: 'numeric',
        } ),
        color: chapters.length % 2 === 0 ? '#4cc27a' : '#2f9a59',
      } ) ;
    } ) ;
    return chapters ;
  } ) ;

  protected ending = computed( () => {
    const hours = Math.floor( this.store.totalHours() ).toLocaleString() ;
    if( this.store.totalHours() === 0 ) return [] ;
    const range = this.range() ;
    if( range ) {
      // Not from the scenes: a day of study can be without an image
      const days = this.store.studyDays()
        .filter( day => day.date >= range.from && day.date <= range.to ) ;
      const part = Math.round( days.reduce( ( sum, day ) => sum + day.seconds, 0 ) / HOUR ) ;
      return [ `${days.length} days`, `${part.toLocaleString()} hours` ] ;
    }
    return [ `${this.store.studyDays().length} days of study`, `${hours} hours`, 'And counting' ] ;
  } ) ;

  /** Towards the next round number of hours. */
  protected goal = computed( () => {
    const total = this.store.totalHours() ;
    const next = ( Math.floor( total / NEXT_GOAL ) + 1 ) * NEXT_GOAL ;
    return {
      next,
      left: Math.ceil( next - total ),
      percent: ( total % NEXT_GOAL ) * 100 / NEXT_GOAL,
    } ;
  } ) ;

  protected milestones = computed( () => {
    const all = this.store.journey()?.milestones ?? [] ;
    // Of the round numbers, only the newest
    return all.filter( ( m, i ) => all.findIndex( other => other.kind === m.kind ) === i )
              .map( milestone => ( {
                ...milestone,
                title: TITLES[ milestone.kind ],
                text: this.textOf( milestone ),
                isDay: milestone.kind === 'HARDEST_DAY',
              } ) ) ;
  } ) ;

  /** The topics of each subject, the ones with the most time first. */
  protected subjects = computed( () => {
    const topics = this.store.journey()?.topics ?? [] ;
    const most = topics[ 0 ]?.seconds ?? 1 ;
    const names = [ ...new Set( topics.map( topic => topic.subject ) ) ] ;
    return names.sort( ( a, b ) => orderOf( a ) - orderOf( b ) ).map( subject => {
      const all = topics.filter( topic => topic.subject === subject ) ;
      return {
        name: shortName( subject ),
        color: colorOf( subject ),
        hours: all.reduce( ( sum, topic ) => sum + topic.seconds, 0 ) / HOUR,
        hidden: Math.max( 0, all.length - TOPICS_AT_FIRST ),
        topics: ( this.showAllTopics() ? all : all.slice( 0, TOPICS_AT_FIRST ) ).map( topic => ( {
          id: topic.id,
          name: topic.name,
          hours: topic.seconds / HOUR,
          percent: topic.seconds * 100 / most,
        } ) ),
      } ;
    } ) ;
  } ) ;
  protected hasMoreTopics = computed( () => this.subjects().some( subject => subject.hidden > 0 ) ) ;

  /** The newest finished day beside earlier ones. */
  protected thenAndNow = computed( () => {
    const days = ( this.store.journey()?.days ?? [] ).filter( day => day.image && day.seconds > 0 ) ;
    const now = days.at( -1 ) ;
    if( !now ) return [] ;

    return [ [ 'A year before', -12 ], [ 'A month before', -1 ], [ 'The latest', 0 ] ].flatMap(
      ( [ label, months ] ) => {
        const wanted = plusMonths( now.date, Number( months ) ) ;
        const day = days.findLast( candidate => candidate.date <= wanted ) ;
        return day ? [ {
          label,
          date: day.date,
          hours: day.seconds / HOUR,
          imageUrl: this.imageUrl( day.date, day.image! ),
        } ] : [] ;
      } ) ;
  } ) ;

  protected months = computed( () => {
    const days = this.store.journey()?.days ?? [] ;
    return this.store.months().toReversed().map( month => {
      const ofMonth = days.filter( day => day.date.startsWith( month ) ) ;
      const last = ofMonth.findLast( day => day.image )! ;
      return {
        month,
        hours: ofMonth.reduce( ( sum, day ) => sum + day.seconds, 0 ) / HOUR,
        imageUrl: this.imageUrl( last.date, last.image! ),
      } ;
    } ) ;
  } ) ;

  constructor() {
    // Another part of the film begins at its beginning
    effect( () => {
      this.range() ;
      this.index.set( 0 ) ;
    } ) ;
  }

  ngOnInit() {
    this.store.loadJourney() ;
  }

  protected openArchive() {
    this.router.navigate( [ '/screenshots/archive' ] ) ;
  }

  protected toTop( element:HTMLElement ) {
    element.scrollIntoView( { behavior: 'smooth' } ) ;
  }

  private imageUrl( date:string, time:string ):string {
    return this.api.imageUrl( {
      date,
      time,
    } ) ;
  }

  private textOf( milestone:Milestone ):string {
    switch( milestone.kind ) {
      case 'CURRENT_STREAK':
      case 'LONGEST_STREAK': return `${milestone.value} days in a row` ;
      case 'HARDEST_DAY': return `${milestone.value.toFixed( 1 )} hours` ;
      default: return `${Math.round( milestone.value ).toLocaleString()} hours` ;
    }
  }
}
