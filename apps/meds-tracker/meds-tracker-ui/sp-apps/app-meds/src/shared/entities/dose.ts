import { dayText } from './day' ;
import { infoOf } from './form' ;
import { Regimen } from './meds' ;

export const WEEKDAYS = [ 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN' ] ;

export function weekdayName( day:string ):string {
  return day.charAt( 0 ) + day.slice( 1 ).toLowerCase() ;
}

/** Such as '1 - 0 - 0 - 0.5 tablets': morning, afternoon, evening and night. */
export function doseText( r:Regimen ):string {
  return [ r.morning, r.afternoon, r.evening, r.night ].join( ' - ' ) + ' ' + infoOf( r.form ).units ;
}

export function perDay( r:Regimen ):number {
  return r.morning + r.afternoon + r.evening + r.night ;
}

/** Such as '1 June 2026 to 5 January 2027'. */
export function periodText( r:Regimen ):string {
  return dayText( r.startDate ) + ( r.endDate ? ` to ${dayText( r.endDate )}` : '' ) ;
}

export function daysOf( r:Regimen ):string {
  switch( r.dayPattern ) {
    case 'DAILY': return 'every day' ;
    case 'WEEKDAYS': return r.weekdays.map( weekdayName ).join( ', ' ) ;
    case 'INTERVAL': return `every ${r.intervalDays} days` ;
  }
}
