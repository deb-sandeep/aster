import { formatDate } from '@angular/common' ;
import { Day } from './meds' ;

const MS_PER_DAY = 86_400_000 ;

export function today():Day {
  const now = new Date() ;
  const pad = ( n:number ) => String( n ).padStart( 2, '0' ) ;
  return `${now.getFullYear()}-${pad( now.getMonth() + 1 )}-${pad( now.getDate() )}` ;
}

/** Whole days from the first to the second. Below 0 if the second is earlier. */
export function daysBetween( from:Day, to:Day ):number {
  // Both are midnight in UTC, so that summer time doesn't matter
  return Math.round( ( Date.parse( to ) - Date.parse( from ) ) / MS_PER_DAY ) ;
}

// Days are calculated in UTC, which has no summer time
function changed( day:Day, change:( date:Date ) => void ):Day {
  const date = new Date( day ) ;
  change( date ) ;
  return date.toISOString().slice( 0, 10 ) ;
}

export function addDays( day:Day, days:number ):Day {
  return changed( day, d => d.setUTCDate( d.getUTCDate() + days ) ) ;
}

export function addMonths( day:Day, months:number ):Day {
  return changed( day, d => d.setUTCMonth( d.getUTCMonth() + months ) ) ;
}

/** All Mondays after the first day, up to the last. */
export function mondays( from:Day, to:Day ):Day[] {
  // Sunday is 0
  const untilMonday = ( 8 - new Date( from ).getUTCDay() ) % 7 || 7 ;
  const days:Day[] = [] ;
  for( let d = addDays( from, untilMonday ) ; d <= to ; d = addDays( d, 7 ) ) {
    days.push( d ) ;
  }
  return days ;
}

/** The first days of all months after the first day, up to the last. */
export function monthStarts( from:Day, to:Day ):Day[] {
  const days:Day[] = [] ;
  for( let d = addMonths( from.slice( 0, 8 ) + '01', 1 ) ; d <= to ; d = addMonths( d, 1 ) ) {
    days.push( d ) ;
  }
  return days ;
}

/** Such as '1 February 2027'. */
export function dayText( day:Day | null ):string {
  return day === null ? '' : formatDate( day, 'd MMMM y', 'en' ) ;
}

export function daysText( days:number ):string {
  return days === 1 ? '1 day' : `${days} days` ;
}
