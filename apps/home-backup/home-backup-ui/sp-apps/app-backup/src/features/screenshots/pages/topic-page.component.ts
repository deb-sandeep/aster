import { DatePipe, DecimalPipe } from '@angular/common' ;
import { Component, computed, effect, inject, signal, untracked } from '@angular/core' ;
import { toSignal } from '@angular/core/rxjs-interop' ;
import { ActivatedRoute, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent,
         ToolbarActionComponent } from '@aster/client-core' ;
import { FilmPlayerComponent } from '../components/film-player.component' ;
import { StudyStore } from '../state/study.store' ;
import { colorOf, shortName } from '../state/subjects' ;

const HOUR = 3600 ;

/** Everything that was done for one topic, as a film. */
@Component( {
  selector: 'topic-page',
  imports: [ AlertsDisplayComponent, DatePipe, DecimalPipe, FilmPlayerComponent, PageTitleComponent,
             PageToolbarComponent, RouterLink, ToolbarActionComponent ],
  templateUrl: './topic-page.component.html',
  styleUrl: './cinema.css'
} )
export class TopicPageComponent {

  protected store = inject( StudyStore ) ;
  private params = toSignal( inject( ActivatedRoute ).paramMap, { requireSync: true } ) ;

  protected index = signal( 0 ) ;
  protected id = computed( () => Number( this.params().get( 'id' ) ) ) ;
  protected topic = computed( () => {
    const topic = this.store.topic()?.topic ;
    return topic ? {
      ...topic,
      hours: topic.seconds / HOUR,
      color: colorOf( topic.subject ),
      subject: shortName( topic.subject ),
    } : null ;
  } ) ;

  /** The images of all sessions, each with its session and the hours until its end. */
  protected scenes = computed( () => {
    const seen = new Set<string>() ;
    let seconds = 0 ;
    return ( this.store.topic()?.sessions ?? [] ).flatMap( ( session, i ) => {
      seconds += session.seconds ;
      const hours = seconds / HOUR ;
      // The image after one session can be the first of the next
      const images = session.images.filter( image => !seen.has( image ) ) ;
      return images.map( image => {
        seen.add( image ) ;
        return {
          date: image.slice( 0, 10 ),
          time: image.slice( 11 ),
          type: session.type,
          number: i + 1,
          hours,
        } ;
      } ) ;
    } ) ;
  } ) ;
  protected scene = computed( () => this.scenes()[ this.index() ] ?? null ) ;

  protected chapters = computed( () => {
    const color = this.topic()?.color ?? '' ;
    const scenes = this.scenes() ;
    return scenes.flatMap( ( scene, at ) => {
      const month = scene.date.slice( 0, 7 ) ;
      return scenes[ at - 1 ]?.date.startsWith( month ) ? [] : [ {
        at,
        color,
        label: new Date( `${month}-01T00:00` ).toLocaleDateString( undefined, {
          month: 'long',
          year: 'numeric',
        } ),
      } ] ;
    } ) ;
  } ) ;

  protected ending = computed( () => {
    const topic = this.topic() ;
    return topic ? [
      topic.name,
      `${topic.sessions.toLocaleString()} sessions on ${topic.days} days`,
      `${Math.round( topic.hours ).toLocaleString()} hours`,
    ] : [] ;
  } ) ;

  constructor() {
    effect( () => {
      const id = this.id() ;
      untracked( () => {
        this.index.set( 0 ) ;
        this.store.loadTopic( id ) ;
      } ) ;
    } ) ;
  }
}
