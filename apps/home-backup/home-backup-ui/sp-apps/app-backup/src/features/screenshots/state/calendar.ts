/**
 * Dates as text, like 2026-01-31, so that no time zone gets in the way. A month
 * is like 2026-01. Weeks are from Sunday to Saturday.
 */

export interface CalendarDay {
  date:string ;
  day:number ;
  inMonth:boolean ;
}

const pad = ( n:number ) => String( n ).padStart( 2, '0' ) ;

export function toDate( date:string ):Date {
  const [ year, month, day ] = date.split( '-' ).map( Number ) ;
  return new Date( year, month - 1, day ?? 1 ) ;
}

export function fromDate( d:Date ):string {
  return `${d.getFullYear()}-${pad( d.getMonth() + 1 )}-${pad( d.getDate() )}` ;
}

/** A month later or earlier, on the same day or the last one that there is. */
export function plusMonths( date:string, months:number ):string {
  const d = toDate( date ) ;
  const last = new Date( d.getFullYear(), d.getMonth() + months + 1, 0 ) ;
  last.setDate( Math.min( d.getDate(), last.getDate() ) ) ;
  return fromDate( last ) ;
}

/** Complete weeks from the one of the first day to the one of the last. */
export function weeksBetween( first:string, last:string ):string[][] {
  const weeks:string[][] = [] ;
  const at = toDate( first ) ;
  at.setDate( at.getDate() - at.getDay() ) ;
  while( fromDate( at ) <= last ) {
    const week:string[] = [] ;
    for( let i = 0; i < 7; i++ ) {
      week.push( fromDate( at ) ) ;
      at.setDate( at.getDate() + 1 ) ;
    }
    weeks.push( week ) ;
  }
  return weeks ;
}

/** Complete weeks, with the days of the months around it. */
export function weeksOf( month:string ):CalendarDay[][] {
  const first = toDate( month ) ;
  const last = fromDate( new Date( first.getFullYear(), first.getMonth() + 1, 0 ) ) ;
  return weeksBetween( `${month}-01`, last ).map( week => week.map( date => ( {
    date,
    day: Number( date.slice( 8 ) ),
    inMonth: date.startsWith( month ),
  } ) ) ) ;
}
