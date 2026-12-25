import { DatePipe } from '@angular/common' ;
import { Component, computed, input, output } from '@angular/core' ;
import { byHour } from '../state/calendar' ;

// A screenshot is made every 5 minutes, so a full hour has 12
const LEVELS = [ 1, 4, 8, 12 ] ;

/** Days by hours, with the number of screenshots in each. */
@Component( {
  selector: 'hour-table',
  imports: [ DatePipe ],
  templateUrl: './hour-table.component.html',
  styleUrl: './hour-table.component.css'
} )
export class HourTableComponent {

  dates = input.required<string[]>() ;
  days = input.required<Record<string, string[]>>() ;
  selected = input<string | null>( null ) ;

  /** Like 2026-01-31T14 */
  hourSelected = output<string>() ;

  protected hours = Array.from( { length: 24 }, ( _, h ) => String( h ).padStart( 2, '0' ) ) ;

  protected rows = computed( () => this.dates().map( date => {
    const counts = byHour( this.days()[ date ] ?? [] ) ;
    return {
      date,
      cells: this.hours.map( hour => {
        const count = counts[ hour ]?.length ?? 0 ;
        return {
          at: `${date}T${hour}`,
          count,
          level: LEVELS.filter( least => count >= least ).length,
        } ;
      } ),
    } ;
  } ) ) ;
}
