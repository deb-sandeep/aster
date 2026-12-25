import { Component, computed, input, output } from '@angular/core' ;
import { StudySession } from '../api/study-api.service' ;
import { colorOf } from '../state/subjects' ;

const DAY_MINUTES = 24 * 60 ;

/** Minutes since midnight of a time like 142500. */
export function minutesOf( time:string ):number {
  return Number( time.slice( 0, 2 ) ) * 60 + Number( time.slice( 2, 4 ) ) ;
}

/** A day from midnight to midnight, with its sessions. A click goes to that time. */
@Component( {
  selector: 'day-timeline',
  templateUrl: './day-timeline.component.html',
  styleUrl: './day-timeline.component.css'
} )
export class DayTimelineComponent {

  sessions = input.required<StudySession[]>() ;

  /** The time that is shown now, like 142500. */
  now = input<string | null>( null ) ;

  /** Like 142500 */
  picked = output<string>() ;

  protected hours = Array.from( { length: 24 }, ( _, hour ) => ( {
    hour,
    time: String( hour ).padStart( 2, '0' ) + '0000',
  } ) ) ;

  protected nowPercent = computed( () => {
    const now = this.now() ;
    return now === null ? null : minutesOf( now ) * 100 / DAY_MINUTES ;
  } ) ;

  protected blocks = computed( () => this.sessions().map( session => {
    const start = minutesOf( timeOf( session.startedAt ) ) ;
    // One that ends after midnight goes to the edge
    const isOver = session.endedAt.slice( 0, 10 ) > session.startedAt.slice( 0, 10 ) ;
    const end = isOver ? DAY_MINUTES : minutesOf( timeOf( session.endedAt ) ) ;
    return {
      id: session.id,
      time: timeOf( session.startedAt ),
      label: `${session.topic ?? session.type}, ${session.startedAt.slice( 11, 16 )}`,
      color: colorOf( session.subject ),
      left: start * 100 / DAY_MINUTES,
      width: Math.max( 0.3, ( end - start ) * 100 / DAY_MINUTES ),
    } ;
  } ) ) ;
}

/** "2026-01-31T14:25:00" as "142500". */
export function timeOf( moment:string ):string {
  return moment.slice( 11, 19 ).replaceAll( ':', '' ).padEnd( 6, '0' ) ;
}
