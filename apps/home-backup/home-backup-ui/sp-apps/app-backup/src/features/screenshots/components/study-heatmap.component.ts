import { DatePipe, DecimalPipe } from '@angular/common' ;
import { Component, computed, input } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { StudyDay } from '../api/study-api.service' ;
import { weeksBetween } from '../state/calendar' ;

const HOUR = 3600 ;
// Hours from which a day is brighter
const LEVELS = [ 0.01, 3, 5, 7, 9 ] ;

/** Every day of the journey as a square: the more hours, the brighter. Its heading goes inside. */
@Component( {
  selector: 'study-heatmap',
  imports: [ DatePipe, DecimalPipe, RouterLink ],
  templateUrl: './study-heatmap.component.html',
  styleUrl: './study-heatmap.component.css'
} )
export class StudyHeatmapComponent {

  days = input.required<StudyDay[]>() ;

  /** The day that is marked, like 2026-01-31. */
  marked = input<string | null>( null ) ;

  protected levels = [ 0, 1, 2, 3, 4, 5 ] ;

  protected weeks = computed( () => {
    const days = this.days() ;
    if( days.length === 0 ) return [] ;

    const known = new Map( days.map( day => [ day.date, day ] ) ) ;
    const first = days[ 0 ].date ;
    const last = days.at( -1 )!.date ;
    let month = '' ;
    return weeksBetween( first, last ).map( week => {
      // The name goes above the first complete week of the month
      const isNew = week[ 0 ].slice( 0, 7 ) !== month && Number( week[ 0 ].slice( 8 ) ) <= 7 ;
      month = isNew ? week[ 0 ].slice( 0, 7 ) : month ;
      return {
        label: isNew ? week[ 0 ] : null,
        cells: week.map( date => {
          const day = known.get( date ) ;
          const hours = ( day?.seconds ?? 0 ) / HOUR ;
          return {
            date,
            hours,
            isInside: date >= first && date <= last,
            hasPage: !!day,
            level: LEVELS.filter( least => hours >= least ).length,
          } ;
        } ),
      } ;
    } ) ;
  } ) ;
}
