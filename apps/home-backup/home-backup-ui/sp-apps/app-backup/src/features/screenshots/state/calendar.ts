/**
 * Dates as text, like 2026-01-31, so that no time zone gets in the way. A month
 * is like 2026-01, and its weeks are the rows of its calendar, from Sunday to
 * Saturday. A week across two months is split between them.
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

/** Complete weeks, with the days of the months around it. */
export function weeksOf( month:string ):CalendarDay[][] {
  const first = toDate( month ) ;
  const weeks:CalendarDay[][] = [] ;
  const at = new Date( first.getFullYear(), first.getMonth(), 1 - first.getDay() ) ;
  do {
    const week:CalendarDay[] = [] ;
    for( let i = 0; i < 7; i++ ) {
      week.push( {
        date: fromDate( at ),
        day: at.getDate(),
        inMonth: at.getMonth() === first.getMonth(),
      } ) ;
      at.setDate( at.getDate() + 1 ) ;
    }
    weeks.push( week ) ;
  } while( at.getMonth() === first.getMonth() ) ;
  return weeks ;
}

/** Number of the week in its month, from 1. */
export function weekOf( date:string ):number {
  const first = toDate( date.slice( 0, 7 ) ) ;
  return Math.floor( ( first.getDay() + toDate( date ).getDate() - 1 ) / 7 ) + 1 ;
}

/** Times like 142500, by hour like 14. */
export function byHour( times:string[] ):Record<string, string[]> {
  const hours:Record<string, string[]> = {} ;
  for( const time of times ) {
    ( hours[ time.slice( 0, 2 ) ] ??= [] ).push( time ) ;
  }
  return hours ;
}

/** The time closest to noon, as a picture for the whole day. */
export function closestToNoon( times:string[] ):string {
  const distance = ( t:string ) =>
    Math.abs( Number( t.slice( 0, 2 ) ) * 60 + Number( t.slice( 2, 4 ) ) - 12 * 60 ) ;
  return times.reduce( ( a, b ) => distance( b ) < distance( a ) ? b : a ) ;
}
