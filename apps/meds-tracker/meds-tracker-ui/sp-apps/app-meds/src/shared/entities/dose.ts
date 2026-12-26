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

/** Such as '1st' or '12th'. */
function ordinal( day:number ):string {
  const isTeen = day >= 11 && day <= 13 ;
  return day + ( isTeen ? 'th' : [ 'th', 'st', 'nd', 'rd' ][ day % 10 ] ?? 'th' ) ;
}

export function daysOf( r:Regimen ):string {
  switch( r.dayPattern ) {
    case 'DAILY': return 'every day' ;
    case 'WEEKDAYS': return 'weekly on ' + r.weekdays.map( weekdayName ).join( ', ' ) ;
    case 'INTERVAL': return `every ${r.intervalDays} days` ;
    case 'MONTHLY': return `monthly on the ${ordinal( r.monthDay! )}` ;
  }
}
