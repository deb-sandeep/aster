import { Component, computed, inject, input } from '@angular/core' ;
import { RouterLink } from '@angular/router' ;
import { ScreenshotApiService, ScreenshotMonth } from '../api/screenshot-api.service' ;
import { closestToNoon, weeksOf } from '../state/calendar' ;

/** A month as a calendar, with the number of screenshots and a picture for each day. */
@Component( {
  selector: 'month-calendar',
  imports: [ RouterLink ],
  templateUrl: './month-calendar.component.html',
  styleUrl: './month-calendar.component.css'
} )
export class MonthCalendarComponent {

  private api = inject( ScreenshotApiService ) ;

  month = input.required<ScreenshotMonth>() ;

  protected weekdays = [ 'Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat' ] ;

  protected weeks = computed( () => weeksOf( this.month().month ).map( ( week, i ) => ( {
    number: i + 1,
    days: week.map( day => {
      const times = day.inMonth ? this.month().days[ day.date ] ?? [] : [] ;
      return {
        ...day,
        count: times.length,
        imageUrl: times.length === 0 ? null : this.api.imageUrl( {
          date: day.date,
          time: closestToNoon( times ),
        } ),
        // The hour of that picture
        at: times.length === 0 ? null : `${day.date}T${closestToNoon( times ).slice( 0, 2 )}`,
      } ;
    } ),
  } ) ) ) ;
}
