import { DecimalPipe } from '@angular/common' ;
import { Component, computed, inject, input } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { ScreenshotApiService } from '../api/screenshot-api.service' ;
import { StudyDay } from '../api/study-api.service' ;
import { weeksOf } from '../state/calendar' ;
import { colorOf } from '../state/subjects' ;

const HOUR = 3600 ;
// A bar over the whole width
const FULL_DAY = 10 * HOUR ;

/** A month with the last image of each day, which shows how the day ended. */
@Component( {
  selector: 'month-calendar',
  imports: [ DecimalPipe, RouterLink ],
  templateUrl: './month-calendar.component.html',
  styleUrl: './month-calendar.component.css'
} )
export class MonthCalendarComponent {

  private api = inject( ScreenshotApiService ) ;

  /** Like 2026-01 */
  month = input.required<string>() ;
  days = input.required<StudyDay[]>() ;

  protected weekdays = [ 'Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat' ] ;

  protected weeks = computed( () => {
    const known = new Map( this.days().map( day => [ day.date, day ] ) ) ;
    return weeksOf( this.month() ).map( week => week.map( cell => {
      const day = cell.inMonth ? known.get( cell.date ) : undefined ;
      const whole = Math.max( FULL_DAY, day?.seconds ?? 0 ) ;
      return {
        ...cell,
        hasPage: !!day,
        hours: ( day?.seconds ?? 0 ) / HOUR,
        imageUrl: day?.image ? this.api.imageUrl( {
          date: day.date,
          time: day.image,
        } ) : null,
        subjects: Object.entries( day?.subjects ?? {} ).map( ( [ subject, seconds ] ) => ( {
          subject,
          color: colorOf( subject ),
          percent: seconds * 100 / whole,
        } ) ),
      } ;
    } ) ) ;
  } ) ;
}
