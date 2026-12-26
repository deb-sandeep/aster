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

export function daysText( days:number ):string {
  return days === 1 ? '1 day' : `${days} days` ;
}
